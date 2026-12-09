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
package org.jwildfire.create.tina.variation;

import java.util.ArrayList;
import java.util.List;

import org.jwildfire.create.tina.base.Flame;
import org.jwildfire.create.tina.base.Layer;
import org.jwildfire.create.tina.base.PostSymmetryType;
import org.jwildfire.create.tina.base.XForm;
import org.jwildfire.create.tina.base.XYZPoint;
import org.jwildfire.create.tina.render.FriezeSymmetry;
import org.jwildfire.create.tina.render.HyperbolicSymmetry;
import org.jwildfire.create.tina.render.PolyhedralSymmetry;
import org.jwildfire.create.tina.render.RandomCopySymmetry;
import org.jwildfire.create.tina.render.SymmetryCut;
import org.jwildfire.create.tina.render.WallpaperSymmetry;

/**
 * GPU form of the post symmetries wallpaper groups, frieze groups, dihedral, hyperbolic {p, q} (all three
 * view models, Moebius pan) and the polyhedral groups, with Cut and Gap. FAFlameWriter puts it into a final transform when a flame is sent to the GPU renderer
 * (FARender), like post_point_symmetry_wf for point symmetry; every point goes to one random copy.
 *
 * All the geometry is precomputed by configure() from the flame's post symmetry settings, using the CPU
 * classes (WallpaperSymmetry, FriezeSymmetry, SymmetryCut, HyperbolicSymmetry), so the GPU picks exactly
 * the same copies. The Java transform below is a line-by-line twin of the CUDA code (same random numbers in
 * the same order), so the GPU path can be checked on the CPU.
 *
 * Modes:
 * <ul>
 * <li>0, lattice (wallpaper rank 2, frieze rank 1): a random coset representative op_k (up to 12, local
 * frame) and a random translation among those that can land in the view; Cut = Dirichlet cell of the
 * reference point (nearest copy found with the reduced lattice basis)</li>
 * <li>1, dihedral: one of n rotations and n mirrors about the centre; Cut = Dirichlet cell (a wedge)</li>
 * <li>2, hyperbolic: a random target point w, uniform in the disk, is folded into the central tile by
 * stepping across violated edges (w -> b(a^-k w)); the steps compose to the Moebius map g of the tile that
 * contains w, so tiles are chosen in proportion to their area. The copy is g(h(z)) with h a random element
 * of the central tile's stabiliser. Cut = wedge of the central tile. Half-plane and band views: the point is
 * taken to the disk with the inverse view map and the copy back with the view map; the target is uniform in the
 * view box (clipped to the model) instead of the disk, so tiles are again chosen by their area in the view.
 * Pan: the target is moved by P^-1 before folding and the copy by P after.</li>
 * <li>3, polyhedral: one of the group's elements e M R5^j, decoded from a random number in the same numbering
 * as PolyhedralSymmetry, turned by the orientation Q; Cut = the cone of the reference direction (all
 * elements are checked).</li>
 * </ul>
 * A point that is cut away is moved far outside the view (it is not plotted).
 */
public class PostSymmetryGroupWFFunc extends VariationFunc implements SupportsGPU {
  private static final long serialVersionUID = 1L;

  public static final String NAME = "post_symmetry_group_wf";
  public static final int MAX_OPS = 12;
  private static final double FAR = 1.0e9;

  private static final String[] BASE = { "mode", "centre_x", "centre_y", "rotation", "ax", "ay", "bx", "by", "rank", "nops",
      "g1min", "g2min", "n1", "n2", "order", "mirror", "p", "q", "mirrors", "radius", "max_steps",
      "cut", "ref_x", "ref_y", "ux", "uy", "vx", "vy", "gap", "cut_start", "cut_width", "view", "pan_re", "pan_im",
      "box_x0", "box_x1", "box_y0", "box_y1", "tilt", "poly_perms", "poly_signs", "poly_cosets", "poly_inv", "poly_ref_x",
      "poly_ref_y", "poly_ref_z" };
  private static final String[] OP_FIELDS = { "m00", "m01", "m10", "m11", "tx", "ty" };
  private static final String[] paramNames;

  static {
    List<String> n = new ArrayList<String>();
    for (String b : BASE) {
      n.add(b);
    }
    for (int k = 0; k < MAX_OPS; k++) {
      for (String f : OP_FIELDS) {
        n.add("op" + k + "_" + f);
      }
    }
    paramNames = n.toArray(new String[n.size()]);
  }

  // parameters, in the order of paramNames
  private final double[] v = new double[paramNames.length];

  private static final int MODE = 0, CX = 1, CY = 2, ROT = 3, AX = 4, AY = 5, BX = 6, BY = 7, RANK = 8, NOPS = 9,
      G1MIN = 10, G2MIN = 11, N1 = 12, N2 = 13, ORDER = 14, MIRROR = 15, P = 16, Q = 17, MIRRORS = 18, RADIUS = 19,
      MAX_STEPS = 20, CUT = 21, REF_X = 22, REF_Y = 23, UX = 24, UY = 25, VX = 26, VY = 27, GAP = 28, CUT_START = 29,
      CUT_WIDTH = 30, VIEW = 31, PAN_RE = 32, PAN_IM = 33, BOX_X0 = 34, BOX_X1 = 35, BOX_Y0 = 36, BOX_Y1 = 37, TILT = 38,
      POLY_PERMS = 39, POLY_SIGNS = 40, POLY_COSETS = 41, POLY_INV = 42, PREF_X = 43, PREF_Y = 44, PREF_Z = 45, OPS = 46;

  public PostSymmetryGroupWFFunc() {
    v[ORDER] = 5;
    v[P] = 7;
    v[Q] = 3;
    v[RADIUS] = 1.0;
    v[MAX_STEPS] = 64;
    v[N1] = 1;
    v[N2] = 1;
    v[NOPS] = 1;
    v[AX] = 1.0;
    v[BY] = 1.0;
    v[RANK] = 2;
    v[OPS + 0] = 1.0;
    v[OPS + 3] = 1.0;
    v[POLY_PERMS] = 3;
    v[POLY_COSETS] = 1;
    v[POLY_INV] = 1;
    v[PREF_X] = 1.0;
  }

  /** whether the GPU path supports a flame's post symmetry type */
  public static boolean supports(PostSymmetryType pType) {
    return pType != null && (pType == PostSymmetryType.DIHEDRAL || pType.isWallpaperGroup() || pType.isFriezeGroup() || pType.isHyperbolic() || pType.isPolyhedral());
  }

  /**
   * The variation for a flame's post symmetry, viewed at pWidth x pHeight (flame units: the flame's own
   * pixels per unit), plus the factor its samples must be weighted by so every copy has the flame's own
   * brightness ([1] of the result, as Double).
   */
  public static Object[] configure(Flame pFlame, int pWidth, int pHeight) {
    PostSymmetryType type = pFlame.getPostSymmetryType();
    PostSymmetryGroupWFFunc f = new PostSymmetryGroupWFFunc();
    double[] v = f.v;
    v[CX] = pFlame.getPostSymmetryCentreX();
    v[CY] = pFlame.getPostSymmetryCentreY();
    v[ROT] = pFlame.getPostSymmetryRotation();
    boolean cut = pFlame.isPostSymmetryCut();
    v[CUT] = cut ? 1 : 0;
    v[GAP] = Math.max(0.0, pFlame.getPostSymmetryGap());
    double weight = 1.0;
    if (type.isWallpaperGroup() || type.isFriezeGroup()) {
      v[MODE] = 0;
      double[][] ops;
      if (type.isWallpaperGroup()) {
        WallpaperSymmetry ws = new WallpaperSymmetry(pFlame, pWidth, pHeight);
        ops = ws.getOps();
        double[] l = ws.getLattice();
        double[] r = ws.getTranslationRange();
        v[AX] = l[0];
        v[AY] = l[1];
        v[BX] = l[2];
        v[BY] = l[3];
        v[RANK] = 2;
        // one extra cell on every side: the GPU's view can be a little larger (rounding of the render size)
        v[G1MIN] = r[0] - 1.0;
        v[G2MIN] = r[1] - 1.0;
        v[N1] = r[2] + 2.0;
        v[N2] = r[3] + 2.0;
        if (cut) {
          SymmetryCut.Wallpaper c = new SymmetryCut.Wallpaper(ws, pFlame.getPostSymmetryCutAngle(), pFlame.getPostSymmetryCutOffset(), 0.0);
          double[] ref = c.getReference(), u = c.getReducedBasis();
          v[REF_X] = ref[0];
          v[REF_Y] = ref[1];
          v[UX] = u[0];
          v[UY] = u[1];
          v[VX] = u[2];
          v[VY] = u[3];
        }
      }
      else {
        FriezeSymmetry fs = new FriezeSymmetry(pFlame, pWidth, pHeight);
        ops = fs.getOps();
        double[] r = fs.getTranslationRange();
        v[AX] = fs.getTranslation();
        v[AY] = 0.0;
        v[BX] = 0.0;
        v[BY] = 0.0;
        v[RANK] = 1;
        v[G1MIN] = r[0] - 1.0;
        v[G2MIN] = 0.0;
        v[N1] = r[1] + 2.0;
        v[N2] = 1.0;
        if (cut) {
          SymmetryCut.Frieze c = new SymmetryCut.Frieze(fs, pFlame.getPostSymmetryCutAngle(), pFlame.getPostSymmetryCutOffset(), 0.0);
          double[] ref = c.getReference();
          v[REF_X] = ref[0];
          v[REF_Y] = ref[1];
          v[UX] = fs.getTranslation();
        }
      }
      v[NOPS] = Math.min(MAX_OPS, ops.length);
      for (int k = 0; k < v[NOPS]; k++) {
        for (int j = 0; j < 6; j++) {
          v[OPS + 6 * k + j] = ops[k][j];
        }
      }
      weight = v[NOPS] * v[N1] * v[N2];
    }
    else if (type == PostSymmetryType.DIHEDRAL) {
      v[MODE] = 1;
      int n = Math.max(1, Math.min(64, pFlame.getPostSymmetryOrder()));
      v[ORDER] = n;
      v[MIRROR] = pFlame.getPostSymmetryRotation();
      if (cut) {
        SymmetryCut sc = SymmetryCut.forDihedral(n, v[CX], v[CY], v[MIRROR], pFlame.getPostSymmetryCutAngle(), 0.0);
        double[] ref = ((SymmetryCut.Finite) sc).getReference();
        v[REF_X] = ref[0];
        v[REF_Y] = ref[1];
      }
      // like point symmetry on the GPU: no extra weight (the CPU divides the brightness by the copies instead)
      weight = 1.0;
    }
    else if (type.isHyperbolic()) {
      v[MODE] = 2;
      int[] pq = HyperbolicSymmetry.validPQ(pFlame.getPostSymmetryHyperP(), pFlame.getPostSymmetryHyperQ());
      v[P] = pq[0];
      v[Q] = pq[1];
      v[MIRRORS] = type == PostSymmetryType.HYPERBOLIC_M ? 1 : 0;
      double d = Math.abs(pFlame.getPostSymmetryDistance());
      v[RADIUS] = d < 1.0e-3 ? 1.0e-3 : d;
      v[MAX_STEPS] = 64;
      if (v[MIRRORS] > 0.5) {
        v[CUT_START] = 0.0;
        v[CUT_WIDTH] = Math.PI / pq[0];
      }
      else {
        v[CUT_START] = Math.toRadians(pFlame.getPostSymmetryCutAngle());
        v[CUT_WIDTH] = 2.0 * Math.PI / pq[0];
      }
      int view = HyperbolicSymmetry.viewIndex(pFlame.getPostSymmetryHyperView());
      v[VIEW] = view;
      double[] pan = HyperbolicSymmetry.panVector(pq[0], pq[1], pFlame.getPostSymmetryPan(), pFlame.getPostSymmetryPanAngle());
      v[PAN_RE] = pan[0];
      v[PAN_IM] = pan[1];
      int stab = (v[MIRRORS] > 0.5 ? 2 : 1) * pq[0];
      if (view == HyperbolicSymmetry.VIEW_DISK) {
        // targets are uniform in the disk, so a copy in the central tile gets area(tile) / (pi |stabiliser|)
        // of the samples; the flame alone would get all of them
        weight = Math.PI * stab / centralTileArea(pq[0], pq[1]);
      }
      else {
        // targets are uniform in the view box (view coordinates, with a margin for the GPU's slightly larger
        // view), clipped to the model; a copy in the central tile gets area(central tile in the view) /
        // (box area |stabiliser|) of the samples
        double[] box = RandomCopySymmetry.localViewBox(pFlame, pWidth, pHeight);
        double x0 = box[0] / v[RADIUS], x1 = box[1] / v[RADIUS], y0 = box[2] / v[RADIUS], y1 = box[3] / v[RADIUS];
        double mx = 0.05 * (x1 - x0), my = 0.05 * (y1 - y0);
        x0 -= mx;
        x1 += mx;
        y0 -= my;
        y1 += my;
        if (view == HyperbolicSymmetry.VIEW_HALF_PLANE) {
          y1 = Math.min(y1, 0.5 - 1.0e-6);
        }
        else {
          y0 = Math.max(y0, -0.25 * Math.PI + 1.0e-6);
          y1 = Math.min(y1, 0.25 * Math.PI - 1.0e-6);
        }
        if (y1 <= y0) {
          y1 = y0;
        }
        v[BOX_X0] = x0;
        v[BOX_X1] = x1;
        v[BOX_Y0] = y0;
        v[BOX_Y1] = y1;
        double area = (x1 - x0) * (y1 - y0);
        double central = HyperbolicSymmetry.get(pFlame, pWidth, pHeight).getCentralArea();
        weight = area > 0.0 ? area * stab / central : 1.0;
      }
    }
    else if (type.isPolyhedral()) {
      v[MODE] = 3;
      int[] spec = PolyhedralSymmetry.spec(type);
      v[POLY_PERMS] = spec[0];
      v[POLY_SIGNS] = spec[1];
      v[POLY_COSETS] = spec[2];
      v[POLY_INV] = spec[3];
      v[TILT] = pFlame.getPostSymmetryTilt();
      if (cut) {
        double[] r = new PolyhedralSymmetry(pFlame).getCut().getReference();
        v[PREF_X] = r[0];
        v[PREF_Y] = r[1];
        v[PREF_Z] = r[2];
      }
      // every sample goes to one of the group's elements, like the CPU (PolyhedralSymmetry.getBrightnessFactor)
      weight = PolyhedralSymmetry.order(spec);
    }
    return new Object[] { f, Double.valueOf(weight) };
  }

  /** Euclidean area of the central tile of {p, q} in the unit disk (polar integration of its boundary) */
  public static double centralTileArea(int p, int q) {
    double om = acosh(Math.cos(Math.PI / q) / Math.sin(Math.PI / p));
    double m = Math.tanh(om / 2.0);
    double ec = (1.0 + m * m) / (2.0 * m), er = (1.0 - m * m) / (2.0 * m);
    // edge 0: the circle |z - ec| = er; in direction t the boundary is at the nearer intersection
    int steps = 20000;
    double half = Math.PI / p, sum = 0.0;
    for (int i = 0; i < steps; i++) {
      double t = -half + (i + 0.5) * 2.0 * half / steps;
      double c = Math.cos(t);
      // r^2 - 2 r ec cos t + ec^2 - er^2 = 0
      double disc = ec * ec * c * c - (ec * ec - er * er);
      double r = ec * c - Math.sqrt(Math.max(0.0, disc));
      sum += 0.5 * r * r;
    }
    return p * sum * 2.0 * half / steps;
  }

  private static double acosh(double x) {
    return Math.log(x + Math.sqrt(x * x - 1.0));
  }

  // ---------------------------------------------------------------------------------------------
  // CPU twin of the GPU code

  @Override
  public void transform(FlameTransformationContext pContext, XForm pXForm, XYZPoint pAffineTP, XYZPoint pVarTP, double pAmount) {
    double[] out = new double[3];
    double r1 = pContext.random(), r2 = pContext.random(), r3 = pContext.random();
    boolean keep = apply(pVarTP.x, pVarTP.y, pVarTP.z, r1, r2, r3, out);
    if (keep) {
      pVarTP.x = out[0];
      pVarTP.y = out[1];
      pVarTP.z = out[2];
    }
    else {
      pVarTP.x = FAR;
      pVarTP.y = FAR;
      pVarTP.doHide = true;
    }
  }

  /** the copy of (x, y) (2D modes) for the random numbers r1..r3; false if it is cut away */
  public boolean apply(double x, double y, double r1, double r2, double r3, double[] out) {
    double[] o = new double[3];
    boolean k = apply(x, y, 0.0, r1, r2, r3, o);
    out[0] = o[0];
    out[1] = o[1];
    return k;
  }

  /** the copy of (x, y, z) for the random numbers r1..r3 into out[0..2]; false if it is cut away. Mirrors getGPUCode(). */
  public boolean apply(double x, double y, double z, double r1, double r2, double r3, double[] out) {
    out[2] = z;
    int mode = (int) Math.round(v[MODE]);
    double cx = v[CX], cy = v[CY];
    double rot = Math.toRadians(v[ROT]);
    double cr = Math.cos(rot), sr = Math.sin(rot);
    double gap = v[GAP] * 0.5;
    boolean cut = v[CUT] > 0.5;
    boolean keep = true;
    if (mode == 0) {
      double dx = x - cx, dy = y - cy;
      double ux = cr * dx + sr * dy, uy = -sr * dx + cr * dy;
      int nops = (int) Math.round(v[NOPS]);
      boolean rank2 = v[RANK] > 1.5;
      double ax = v[AX], ay = v[AY], bx = v[BX], by = v[BY];
      double det = ax * by - bx * ay;
      double i00 = rank2 ? by / det : 1.0 / ax, i01 = rank2 ? -bx / det : 0.0, i10 = rank2 ? -ay / det : 0.0, i11 = rank2 ? ax / det : 0.0;
      if (cut) {
        double rx = v[REF_X], ry = v[REF_Y];
        double uux = v[UX], uuy = v[UY], vvx = v[VX], vvy = v[VY];
        double udet = uux * vvy - vvx * uuy;
        double j00 = rank2 ? vvy / udet : 1.0 / uux, j01 = rank2 ? -vvx / udet : 0.0, j10 = rank2 ? -uuy / udet : 0.0, j11 = rank2 ? uux / udet : 0.0;
        double s2 = ax * ax + ay * ay;
        double ex0 = ux - rx, ey0 = uy - ry;
        double d0 = ex0 * ex0 + ey0 * ey0;
        int jr = rank2 ? 1 : 0;
        for (int k = 0; k < nops && keep; k++) {
          int o = OPS + 6 * k;
          double ocx = v[o] * rx + v[o + 1] * ry + v[o + 4], ocy = v[o + 2] * rx + v[o + 3] * ry + v[o + 5];
          double wx = ux - ocx, wy = uy - ocy;
          double t1 = Math.rint(j00 * wx + j01 * wy), t2 = Math.rint(j10 * wx + j11 * wy);
          for (int i = -1; i <= 1 && keep; i++) {
            for (int j = -jr; j <= jr && keep; j++) {
              double tx = (t1 + i) * uux + (t2 + j) * vvx, ty = (t1 + i) * uuy + (t2 + j) * vvy;
              double qcx = ocx + tx - rx, qcy = ocy + ty - ry;
              double qc2 = qcx * qcx + qcy * qcy;
              if (qc2 < 1.0e-10 * s2) {
                continue;
              }
              double fx = wx - tx, fy = wy - ty;
              double diff = fx * fx + fy * fy - d0;
              if (diff < 0.0 || (gap > 0.0 && diff < 2.0 * gap * Math.sqrt(qc2))) {
                keep = false;
              }
            }
          }
        }
      }
      int k = (int) (r1 * nops);
      if (k >= nops) {
        k = nops - 1;
      }
      int o = OPS + 6 * k;
      double px = v[o] * ux + v[o + 1] * uy + v[o + 4];
      double py = v[o + 2] * ux + v[o + 3] * uy + v[o + 5];
      double f1 = i00 * px + i01 * py, f2 = i10 * px + i11 * py;
      int n1 = (int) Math.round(v[N1]), n2 = (int) Math.round(v[N2]);
      int d1 = (int) (r2 * n1), d2 = (int) (r3 * n2);
      if (d1 >= n1) {
        d1 = n1 - 1;
      }
      if (d2 >= n2) {
        d2 = n2 - 1;
      }
      double k1 = Math.floor(v[G1MIN] - f1) + d1;
      double k2 = rank2 ? Math.floor(v[G2MIN] - f2) + d2 : 0.0;
      px += k1 * ax + k2 * bx;
      py += k1 * ay + k2 * by;
      out[0] = cx + cr * px - sr * py;
      out[1] = cy + sr * px + cr * py;
    }
    else if (mode == 1) {
      int n = (int) Math.round(v[ORDER]);
      double m2 = Math.toRadians(2.0 * v[MIRROR]);
      double c2 = Math.cos(m2), s2 = Math.sin(m2);
      double dx = x - cx, dy = y - cy;
      if (cut) {
        double rx = v[REF_X] - cx, ry = v[REF_Y] - cy;
        double mx = c2 * rx + s2 * ry, my = s2 * rx - c2 * ry;
        double ex0 = dx - rx, ey0 = dy - ry;
        double d0 = ex0 * ex0 + ey0 * ey0;
        for (int i = 0; i < n && keep; i++) {
          double a = 2.0 * Math.PI * i / n, ca = Math.cos(a), sa = Math.sin(a);
          for (int m = 0; m < 2 && keep; m++) {
            if (i == 0 && m == 0) {
              continue;
            }
            double bx = m == 0 ? rx : mx, by = m == 0 ? ry : my;
            double qx = ca * bx - sa * by, qy = sa * bx + ca * by;
            double qcx = qx - rx, qcy = qy - ry;
            double fx = dx - qx, fy = dy - qy;
            double diff = fx * fx + fy * fy - d0;
            if (diff < 2.0 * gap * Math.sqrt(qcx * qcx + qcy * qcy)) {
              keep = false;
            }
          }
        }
      }
      int i = (int) (r1 * n);
      if (i >= n) {
        i = n - 1;
      }
      double a = 2.0 * Math.PI * i / n, ca = Math.cos(a), sa = Math.sin(a);
      double bx = dx, by = dy;
      if (r2 >= 0.5) {
        bx = c2 * dx + s2 * dy;
        by = s2 * dx - c2 * dy;
      }
      out[0] = cx + ca * bx - sa * by;
      out[1] = cy + sa * bx + ca * by;
    }
    else if (mode == 2) {
      int p = (int) Math.round(v[P]), q = (int) Math.round(v[Q]);
      boolean mirrors = v[MIRRORS] > 0.5;
      double R = v[RADIUS];
      int view = (int) Math.round(v[VIEW]);
      double pr = v[PAN_RE], pi = v[PAN_IM];
      double dx = x - cx, dy = y - cy;
      double zx = (cr * dx + sr * dy) / R, zy = (-sr * dx + cr * dy) / R;
      if (view == 1) {
        // z = w / (w + i), w = -u
        if (!(zy < 0.5)) {
          keep = false;
        }
        zx = -zx;
        zy = -zy;
        double d = zx * zx + (zy + 1.0) * (zy + 1.0);
        double nx = (zx * zx + zy * zy + zy) / d, ny = -zx / d;
        zx = nx;
        zy = ny;
      }
      else if (view == 2) {
        // z = tanh(u)
        if (!(Math.abs(zy) < 0.25 * Math.PI) || Math.abs(zx) > 40.0) {
          keep = false;
          zx = 0.0;
          zy = 0.0;
        }
        double d = Math.cosh(2.0 * zx) + Math.cos(2.0 * zy);
        double nx = Math.sinh(2.0 * zx) / d, ny = Math.sin(2.0 * zy) / d;
        zx = nx;
        zy = ny;
      }
      double zr2 = zx * zx + zy * zy;
      if (zr2 >= 1.0) {
        keep = false;
      }
      double om = acosh(Math.cos(Math.PI / q) / Math.sin(Math.PI / p));
      double m = Math.tanh(om / 2.0);
      double ec = (1.0 + m * m) / (2.0 * m), er = (1.0 - m * m) / (2.0 * m);
      double step = 2.0 * Math.PI / p;
      if (cut && keep) {
        double gd = gap / R;
        double r = Math.sqrt(zr2);
        double t = Math.atan2(zy, zx) - v[CUT_START];
        t -= 2.0 * Math.PI * Math.floor(t / (2.0 * Math.PI));
        double w = v[CUT_WIDTH];
        if (t >= w) {
          keep = false;
        }
        if (gd > 0.0) {
          double e1 = t < 0.5 * Math.PI ? r * Math.sin(t) : r;
          double e2 = (w - t) < 0.5 * Math.PI ? r * Math.sin(w - t) : r;
          if (e1 < gd || e2 < gd) {
            keep = false;
          }
        }
        for (int k = 0; k < p; k++) {
          double ex = ec * Math.cos(k * step), ey = ec * Math.sin(k * step);
          if (Math.hypot(zx - ex, zy - ey) - er < gd) {
            keep = false;
          }
        }
      }
      // stabiliser element h
      int ns = mirrors ? 2 * p : p;
      int s = (int) (r3 * ns);
      if (s >= ns) {
        s = ns - 1;
      }
      double hx = zx, hy = (s >= p) ? -zy : zy;
      double ha = (s % p) * step, hc = Math.cos(ha), hs = Math.sin(ha);
      double hzx = hc * hx - hs * hy, hzy = hs * hx + hc * hy;
      // target w, uniform in the disk (disk view) or in the view box (other views), moved by P^-1 and folded into
      // the central tile; g accumulates the tile's map
      double wx, wy;
      if (view == 0) {
        double wr = Math.sqrt(r1), wt = 2.0 * Math.PI * r2;
        wx = wr * Math.cos(wt);
        wy = wr * Math.sin(wt);
      }
      else {
        double tx = v[BOX_X0] + r1 * (v[BOX_X1] - v[BOX_X0]), ty = v[BOX_Y0] + r2 * (v[BOX_Y1] - v[BOX_Y0]);
        if (view == 1) {
          tx = -tx;
          ty = -ty;
          double d = tx * tx + (ty + 1.0) * (ty + 1.0);
          wx = (tx * tx + ty * ty + ty) / d;
          wy = -tx / d;
        }
        else {
          double tc = Math.max(-40.0, Math.min(40.0, tx));
          double d = Math.cosh(2.0 * tc) + Math.cos(2.0 * ty);
          wx = Math.sinh(2.0 * tc) / d;
          wy = Math.sin(2.0 * ty) / d;
        }
      }
      {
        // P^-1(w) = (w - a) / (1 - conj(a) w)
        double nr = wx - pr, ni = wy - pi, dr = 1.0 - (pr * wx + pi * wy), di = -(pr * wy - pi * wx);
        double dd = dr * dr + di * di;
        double qx = (nr * dr + ni * di) / dd, qy = (ni * dr - nr * di) / dd;
        wx = qx;
        wy = qy;
      }
      // g = {Ar, Ai, Br, Bi, Cr, Ci, Dr, Di}
      double gAr = 1, gAi = 0, gBr = 0, gBi = 0, gCr = 0, gCi = 0, gDr = 1, gDi = 0;
      int maxSteps = (int) Math.round(v[MAX_STEPS]);
      boolean inside = false;
      for (int it = 0; it < maxSteps && !inside; it++) {
        int kk = -1;
        int k0 = (int) Math.floor(Math.atan2(wy, wx) / step + 0.5);
        for (int j = 0; j < p && kk < 0; j++) {
          // the edge facing w first, then the others
          int k = ((k0 + (j % 2 == 0 ? j / 2 : -(j + 1) / 2)) % p + p) % p;
          double ex = ec * Math.cos(k * step), ey = ec * Math.sin(k * step);
          double fx = wx - ex, fy = wy - ey;
          if (fx * fx + fy * fy < er * er) {
            kk = k;
          }
        }
        if (kk < 0) {
          inside = true;
        }
        else {
          // w <- b(a^-k w), b = half turn about m: T(-T^-1(z)), T(z) = (z + m) / (m z + 1)
          double ca = Math.cos(-kk * step), sa = Math.sin(-kk * step);
          double ax = ca * wx - sa * wy, ay = sa * wx + ca * wy;
          // u = (z - m) / (1 - m z)
          double nr = ax - m, ni = ay, dr = 1.0 - m * ax, di = -m * ay;
          double dd = dr * dr + di * di;
          double ur = -(nr * dr + ni * di) / dd, ui = -(ni * dr - nr * di) / dd;
          // (u + m) / (m u + 1)
          nr = ur + m;
          ni = ui;
          dr = m * ur + 1.0;
          di = m * ui;
          dd = dr * dr + di * di;
          wx = (nr * dr + ni * di) / dd;
          wy = (ni * dr - nr * di) / dd;
          // g <- g * (rot(k) * B), B = T H T^-1 = [[-(1+m^2), 2m], [-2m, 1+m^2]] / (1 - m^2) up to scale
          double e = 0.5 * kk * step, ec2 = Math.cos(e), es = Math.sin(e);
          // rot(k) = [[e^{ie}, 0], [0, e^{-ie}]]; M = rot * B
          double b00 = -(1.0 + m * m), b01 = 2.0 * m, b10 = -2.0 * m, b11 = 1.0 + m * m;
          double mAr = ec2 * b00, mAi = es * b00, mBr = ec2 * b01, mBi = es * b01;
          double mCr = ec2 * b10, mCi = -es * b10, mDr = ec2 * b11, mDi = -es * b11;
          double nAr = gAr * mAr - gAi * mAi + gBr * mCr - gBi * mCi, nAi = gAr * mAi + gAi * mAr + gBr * mCi + gBi * mCr;
          double nBr = gAr * mBr - gAi * mBi + gBr * mDr - gBi * mDi, nBi = gAr * mBi + gAi * mBr + gBr * mDi + gBi * mDr;
          double nCr = gCr * mAr - gCi * mAi + gDr * mCr - gDi * mCi, nCi = gCr * mAi + gCi * mAr + gDr * mCi + gDi * mCr;
          double nDr = gCr * mBr - gCi * mBi + gDr * mDr - gDi * mDi, nDi = gCr * mBi + gCi * mBr + gDr * mDi + gDi * mDr;
          // keep the numbers bounded (the map does not change with a common factor)
          double sc = 1.0 / Math.sqrt(nAr * nAr + nAi * nAi + nBr * nBr + nBi * nBi + 1.0e-300);
          gAr = nAr * sc;
          gAi = nAi * sc;
          gBr = nBr * sc;
          gBi = nBi * sc;
          gCr = nCr * sc;
          gCi = nCi * sc;
          gDr = nDr * sc;
          gDi = nDi * sc;
        }
      }
      if (!inside) {
        keep = false;
      }
      // copy = g(h(z))
      double nr = gAr * hzx - gAi * hzy + gBr, ni = gAr * hzy + gAi * hzx + gBi;
      double dr = gCr * hzx - gCi * hzy + gDr, di = gCr * hzy + gCi * hzx + gDi;
      double dd = dr * dr + di * di;
      double ox = (nr * dr + ni * di) / dd, oy = (ni * dr - nr * di) / dd;
      // P(o) = (o + a) / (conj(a) o + 1)
      nr = ox + pr;
      ni = oy + pi;
      dr = pr * ox + pi * oy + 1.0;
      di = pr * oy - pi * ox;
      dd = dr * dr + di * di;
      double px = (nr * dr + ni * di) / dd, py = (ni * dr - nr * di) / dd;
      ox = px;
      oy = py;
      if (view == 1) {
        // u = -i z / (1 - z)
        double d = (1.0 - ox) * (1.0 - ox) + oy * oy;
        double ux = oy / d, uy = -(ox - ox * ox - oy * oy) / d;
        ox = ux;
        oy = uy;
      }
      else if (view == 2) {
        // u = artanh z
        double ux = 0.25 * Math.log(((1.0 + ox) * (1.0 + ox) + oy * oy) / ((1.0 - ox) * (1.0 - ox) + oy * oy));
        double uy = 0.5 * (Math.atan2(oy, 1.0 + ox) - Math.atan2(-oy, 1.0 - ox));
        ox = ux;
        oy = uy;
      }
      ox *= R;
      oy *= R;
      out[0] = cx + cr * ox - sr * oy;
      out[1] = cy + sr * ox + cr * oy;
    }
    else {
      // polyhedral: Q = Rx(tilt) Rz(spin)
      double ct = Math.cos(Math.toRadians(v[TILT])), st = Math.sin(Math.toRadians(v[TILT]));
      double q0 = cr, q1 = -sr, q2 = 0.0, q3 = ct * sr, q4 = ct * cr, q5 = -st, q6 = st * sr, q7 = st * cr, q8 = ct;
      double dx = x - cx, dy = y - cy, dz = z;
      // l = Q^T (p - c)
      double lx = q0 * dx + q3 * dy + q6 * dz, ly = q1 * dx + q4 * dy + q7 * dz, lz = q2 * dx + q5 * dy + q8 * dz;
      int[] spec = { (int) Math.round(v[POLY_PERMS]), (int) Math.round(v[POLY_SIGNS]), (int) Math.round(v[POLY_COSETS]), (int) Math.round(v[POLY_INV]) };
      int order = spec[0] * (spec[1] == 1 ? 8 : 4) * spec[2] * spec[3];
      double[] g = new double[9];
      if (cut) {
        double rx = v[PREF_X], ry = v[PREF_Y], rz = v[PREF_Z];
        double l2 = lx * lx + ly * ly + lz * lz;
        for (int k = 1; k < order && keep; k++) {
          polyElement(spec, k, g);
          double wx = rx - (g[0] * rx + g[1] * ry + g[2] * rz), wy = ry - (g[3] * rx + g[4] * ry + g[5] * rz), wz = rz - (g[6] * rx + g[7] * ry + g[8] * rz);
          double wl = Math.sqrt(wx * wx + wy * wy + wz * wz);
          if (wl < 1.0e-6) {
            continue;
          }
          double diff = 2.0 * (lx * wx + ly * wy + lz * wz);
          if (diff < -1.0e-6 * Math.sqrt(l2) * wl || (gap > 0.0 && diff < 2.0 * gap * wl)) {
            keep = false;
          }
        }
      }
      int k = (int) (r1 * order);
      if (k >= order) {
        k = order - 1;
      }
      polyElement(spec, k, g);
      double gx = g[0] * lx + g[1] * ly + g[2] * lz, gy = g[3] * lx + g[4] * ly + g[5] * lz, gz = g[6] * lx + g[7] * ly + g[8] * lz;
      out[0] = cx + q0 * gx + q1 * gy + q2 * gz;
      out[1] = cy + q3 * gx + q4 * gy + q5 * gz;
      out[2] = q6 * gx + q7 * gy + q8 * gz;
    }
    return keep;
  }

  /** element k of a polyhedral group into g (row-major); the same steps as the GPU code (and PolyhedralSymmetry.element) */
  static void polyElement(int[] spec, int k, double[] g) {
    int ns = spec[1] == 1 ? 8 : 4;
    int s = k % ns;
    k /= ns;
    int pi = k % spec[0];
    k /= spec[0];
    int j = k % spec[2];
    k /= spec[2];
    int inv = k;
    int bits;
    if (spec[1] == 1) {
      bits = s;
    }
    else if (spec[1] == 0 || pi < 3) {
      bits = s == 0 ? 0 : (s == 1 ? 3 : (s == 2 ? 5 : 6));
    }
    else {
      bits = s == 0 ? 1 : (s == 1 ? 2 : (s == 2 ? 4 : 7));
    }
    // permutation pi: row r has its entry in column c_r
    int c0 = pi == 0 || pi == 4 ? 0 : (pi == 1 || pi == 3 ? 1 : 2);
    int c1 = pi == 0 || pi == 5 ? 1 : (pi == 1 || pi == 4 ? 2 : 0);
    int c2 = pi == 0 || pi == 3 ? 2 : (pi == 1 || pi == 5 ? 0 : 1);
    double e = inv == 0 ? 1.0 : -1.0;
    double s0 = (bits & 1) != 0 ? -e : e, s1 = (bits & 2) != 0 ? -e : e, s2 = (bits & 4) != 0 ? -e : e;
    // R5^j: rotation by 72 j degrees about (0, 1, phi) / |.|
    double phi = 1.6180339887498949, nn = Math.sqrt(1.0 + phi * phi);
    double ax = 0.0, ay = 1.0 / nn, az = phi / nn;
    double ang = 2.0 * Math.PI * j / 5.0, ca = Math.cos(ang), sa = Math.sin(ang), t = 1.0 - ca;
    double[] r5 = { t * ax * ax + ca, t * ax * ay - sa * az, t * ax * az + sa * ay, t * ax * ay + sa * az, t * ay * ay + ca, t * ay * az - sa * ax, t * ax * az - sa * ay, t * ay * az + sa * ax, t * az * az + ca };
    // g = M R5^j: row r of M is s_r e_{c_r}, so row r of g is s_r times row c_r of R5^j
    for (int col = 0; col < 3; col++) {
      g[col] = s0 * r5[3 * c0 + col];
      g[3 + col] = s1 * r5[3 * c1 + col];
      g[6 + col] = s2 * r5[3 * c2 + col];
    }
  }

  // ---------------------------------------------------------------------------------------------
  // GPU code: the same steps as apply(), in single precision

  @Override
  public String getGPUCode(FlameTransformationContext context) {
    String P = "__" + NAME + "_";
    StringBuilder s = new StringBuilder();
    s.append("{\n");
    s.append("  float psg_r1 = RANDFLOAT(), psg_r2 = RANDFLOAT(), psg_r3 = RANDFLOAT();\n");
    s.append("  int psg_mode = lroundf(" + P + "mode);\n");
    s.append("  float psg_cx = " + P + "centre_x, psg_cy = " + P + "centre_y;\n");
    s.append("  float psg_rot = " + P + "rotation * PI / 180.0f;\n");
    s.append("  float psg_cr = cosf(psg_rot), psg_sr = sinf(psg_rot);\n");
    s.append("  float psg_gap = " + P + "gap * 0.5f;\n");
    s.append("  int psg_cut = " + P + "cut > 0.5f;\n");
    s.append("  int psg_keep = 1;\n");
    s.append("  float psg_ox = __px, psg_oy = __py, psg_oz = __pz;\n");
    // ---- mode 0: lattice
    s.append("  if (psg_mode == 0) {\n");
    s.append("    float psg_dx = __px - psg_cx, psg_dy = __py - psg_cy;\n");
    s.append("    float psg_ux = psg_cr * psg_dx + psg_sr * psg_dy, psg_uy = -psg_sr * psg_dx + psg_cr * psg_dy;\n");
    s.append("    int psg_nops = lroundf(" + P + "nops);\n");
    s.append("    int psg_rank2 = " + P + "rank > 1.5f;\n");
    s.append("    float psg_ax = " + P + "ax, psg_ay = " + P + "ay, psg_bx = " + P + "bx, psg_by = " + P + "by;\n");
    s.append("    float psg_det = psg_ax * psg_by - psg_bx * psg_ay;\n");
    s.append("    float psg_i00 = psg_rank2 ? psg_by / psg_det : 1.0f / psg_ax, psg_i01 = psg_rank2 ? -psg_bx / psg_det : 0.0f;\n");
    s.append("    float psg_i10 = psg_rank2 ? -psg_ay / psg_det : 0.0f, psg_i11 = psg_rank2 ? psg_ax / psg_det : 0.0f;\n");
    s.append("    float psg_op[" + (6 * MAX_OPS) + "];\n");
    for (int k = 0; k < MAX_OPS; k++) {
      for (int j = 0; j < 6; j++) {
        s.append("    psg_op[" + (6 * k + j) + "] = " + P + "op" + k + "_" + OP_FIELDS[j] + ";\n");
      }
    }
    s.append("    if (psg_cut) {\n");
    s.append("      float psg_rx = " + P + "ref_x, psg_ry = " + P + "ref_y;\n");
    s.append("      float psg_uux = " + P + "ux, psg_uuy = " + P + "uy, psg_vvx = " + P + "vx, psg_vvy = " + P + "vy;\n");
    s.append("      float psg_udet = psg_uux * psg_vvy - psg_vvx * psg_uuy;\n");
    s.append("      float psg_j00 = psg_rank2 ? psg_vvy / psg_udet : 1.0f / psg_uux, psg_j01 = psg_rank2 ? -psg_vvx / psg_udet : 0.0f;\n");
    s.append("      float psg_j10 = psg_rank2 ? -psg_uuy / psg_udet : 0.0f, psg_j11 = psg_rank2 ? psg_uux / psg_udet : 0.0f;\n");
    s.append("      float psg_s2 = psg_ax * psg_ax + psg_ay * psg_ay;\n");
    s.append("      float psg_ex0 = psg_ux - psg_rx, psg_ey0 = psg_uy - psg_ry;\n");
    s.append("      float psg_d0 = psg_ex0 * psg_ex0 + psg_ey0 * psg_ey0;\n");
    s.append("      int psg_jr = psg_rank2 ? 1 : 0;\n");
    s.append("      for (int psg_k = 0; psg_k < psg_nops && psg_keep; psg_k++) {\n");
    s.append("        int psg_o = 6 * psg_k;\n");
    s.append("        float psg_ocx = psg_op[psg_o] * psg_rx + psg_op[psg_o + 1] * psg_ry + psg_op[psg_o + 4];\n");
    s.append("        float psg_ocy = psg_op[psg_o + 2] * psg_rx + psg_op[psg_o + 3] * psg_ry + psg_op[psg_o + 5];\n");
    s.append("        float psg_wx = psg_ux - psg_ocx, psg_wy = psg_uy - psg_ocy;\n");
    s.append("        float psg_t1 = rintf(psg_j00 * psg_wx + psg_j01 * psg_wy), psg_t2 = rintf(psg_j10 * psg_wx + psg_j11 * psg_wy);\n");
    s.append("        for (int psg_i = -1; psg_i <= 1 && psg_keep; psg_i++) {\n");
    s.append("          for (int psg_j = -psg_jr; psg_j <= psg_jr && psg_keep; psg_j++) {\n");
    s.append("            float psg_tx = (psg_t1 + psg_i) * psg_uux + (psg_t2 + psg_j) * psg_vvx, psg_ty = (psg_t1 + psg_i) * psg_uuy + (psg_t2 + psg_j) * psg_vvy;\n");
    s.append("            float psg_qcx = psg_ocx + psg_tx - psg_rx, psg_qcy = psg_ocy + psg_ty - psg_ry;\n");
    s.append("            float psg_qc2 = psg_qcx * psg_qcx + psg_qcy * psg_qcy;\n");
    s.append("            if (psg_qc2 >= 1.0e-10f * psg_s2) {\n");
    s.append("              float psg_fx = psg_wx - psg_tx, psg_fy = psg_wy - psg_ty;\n");
    s.append("              float psg_diff = psg_fx * psg_fx + psg_fy * psg_fy - psg_d0;\n");
    s.append("              if (psg_diff < 0.0f || (psg_gap > 0.0f && psg_diff < 2.0f * psg_gap * sqrtf(psg_qc2))) psg_keep = 0;\n");
    s.append("            }\n");
    s.append("          }\n");
    s.append("        }\n");
    s.append("      }\n");
    s.append("    }\n");
    s.append("    int psg_kk = (int) (psg_r1 * psg_nops);\n");
    s.append("    if (psg_kk >= psg_nops) psg_kk = psg_nops - 1;\n");
    s.append("    int psg_o2 = 6 * psg_kk;\n");
    s.append("    float psg_px = psg_op[psg_o2] * psg_ux + psg_op[psg_o2 + 1] * psg_uy + psg_op[psg_o2 + 4];\n");
    s.append("    float psg_py = psg_op[psg_o2 + 2] * psg_ux + psg_op[psg_o2 + 3] * psg_uy + psg_op[psg_o2 + 5];\n");
    s.append("    float psg_f1 = psg_i00 * psg_px + psg_i01 * psg_py, psg_f2 = psg_i10 * psg_px + psg_i11 * psg_py;\n");
    s.append("    int psg_n1 = lroundf(" + P + "n1), psg_n2 = lroundf(" + P + "n2);\n");
    s.append("    int psg_d1 = (int) (psg_r2 * psg_n1), psg_d2 = (int) (psg_r3 * psg_n2);\n");
    s.append("    if (psg_d1 >= psg_n1) psg_d1 = psg_n1 - 1;\n");
    s.append("    if (psg_d2 >= psg_n2) psg_d2 = psg_n2 - 1;\n");
    s.append("    float psg_k1 = floorf(" + P + "g1min - psg_f1) + psg_d1;\n");
    s.append("    float psg_k2 = psg_rank2 ? floorf(" + P + "g2min - psg_f2) + psg_d2 : 0.0f;\n");
    s.append("    psg_px += psg_k1 * psg_ax + psg_k2 * psg_bx;\n");
    s.append("    psg_py += psg_k1 * psg_ay + psg_k2 * psg_by;\n");
    s.append("    psg_ox = psg_cx + psg_cr * psg_px - psg_sr * psg_py;\n");
    s.append("    psg_oy = psg_cy + psg_sr * psg_px + psg_cr * psg_py;\n");
    s.append("  }\n");
    // ---- mode 1: dihedral
    s.append("  else if (psg_mode == 1) {\n");
    s.append("    int psg_n = lroundf(" + P + "order);\n");
    s.append("    float psg_m2 = 2.0f * " + P + "mirror * PI / 180.0f;\n");
    s.append("    float psg_c2 = cosf(psg_m2), psg_s2 = sinf(psg_m2);\n");
    s.append("    float psg_dx = __px - psg_cx, psg_dy = __py - psg_cy;\n");
    s.append("    if (psg_cut) {\n");
    s.append("      float psg_rx = " + P + "ref_x - psg_cx, psg_ry = " + P + "ref_y - psg_cy;\n");
    s.append("      float psg_mx = psg_c2 * psg_rx + psg_s2 * psg_ry, psg_my = psg_s2 * psg_rx - psg_c2 * psg_ry;\n");
    s.append("      float psg_ex0 = psg_dx - psg_rx, psg_ey0 = psg_dy - psg_ry;\n");
    s.append("      float psg_d0 = psg_ex0 * psg_ex0 + psg_ey0 * psg_ey0;\n");
    s.append("      for (int psg_i = 0; psg_i < psg_n && psg_keep; psg_i++) {\n");
    s.append("        float psg_a = 2.0f * PI * psg_i / psg_n, psg_ca = cosf(psg_a), psg_sa = sinf(psg_a);\n");
    s.append("        for (int psg_m = 0; psg_m < 2 && psg_keep; psg_m++) {\n");
    s.append("          if (psg_i == 0 && psg_m == 0) continue;\n");
    s.append("          float psg_bx = psg_m == 0 ? psg_rx : psg_mx, psg_by = psg_m == 0 ? psg_ry : psg_my;\n");
    s.append("          float psg_qx = psg_ca * psg_bx - psg_sa * psg_by, psg_qy = psg_sa * psg_bx + psg_ca * psg_by;\n");
    s.append("          float psg_qcx = psg_qx - psg_rx, psg_qcy = psg_qy - psg_ry;\n");
    s.append("          float psg_fx = psg_dx - psg_qx, psg_fy = psg_dy - psg_qy;\n");
    s.append("          float psg_diff = psg_fx * psg_fx + psg_fy * psg_fy - psg_d0;\n");
    s.append("          if (psg_diff < 2.0f * psg_gap * sqrtf(psg_qcx * psg_qcx + psg_qcy * psg_qcy)) psg_keep = 0;\n");
    s.append("        }\n");
    s.append("      }\n");
    s.append("    }\n");
    s.append("    int psg_i2 = (int) (psg_r1 * psg_n);\n");
    s.append("    if (psg_i2 >= psg_n) psg_i2 = psg_n - 1;\n");
    s.append("    float psg_a2 = 2.0f * PI * psg_i2 / psg_n, psg_ca2 = cosf(psg_a2), psg_sa2 = sinf(psg_a2);\n");
    s.append("    float psg_bx2 = psg_dx, psg_by2 = psg_dy;\n");
    s.append("    if (psg_r2 >= 0.5f) {\n");
    s.append("      psg_bx2 = psg_c2 * psg_dx + psg_s2 * psg_dy;\n");
    s.append("      psg_by2 = psg_s2 * psg_dx - psg_c2 * psg_dy;\n");
    s.append("    }\n");
    s.append("    psg_ox = psg_cx + psg_ca2 * psg_bx2 - psg_sa2 * psg_by2;\n");
    s.append("    psg_oy = psg_cy + psg_sa2 * psg_bx2 + psg_ca2 * psg_by2;\n");
    s.append("  }\n");
    // ---- mode 2: hyperbolic
    s.append("  else if (psg_mode == 2) {\n");
    s.append("    int psg_p = lroundf(" + P + "p), psg_q = lroundf(" + P + "q);\n");
    s.append("    int psg_mirrors = " + P + "mirrors > 0.5f;\n");
    s.append("    float psg_R = " + P + "radius;\n");
    s.append("    int psg_view = lroundf(" + P + "view);\n");
    s.append("    float psg_pr = " + P + "pan_re, psg_pi = " + P + "pan_im;\n");
    s.append("    float psg_dx = __px - psg_cx, psg_dy = __py - psg_cy;\n");
    s.append("    float psg_zx = (psg_cr * psg_dx + psg_sr * psg_dy) / psg_R, psg_zy = (-psg_sr * psg_dx + psg_cr * psg_dy) / psg_R;\n");
    s.append("    if (psg_view == 1) {\n");
    s.append("      if (!(psg_zy < 0.5f)) psg_keep = 0;\n");
    s.append("      psg_zx = -psg_zx; psg_zy = -psg_zy;\n");
    s.append("      float psg_vd = psg_zx * psg_zx + (psg_zy + 1.0f) * (psg_zy + 1.0f);\n");
    s.append("      float psg_vx = (psg_zx * psg_zx + psg_zy * psg_zy + psg_zy) / psg_vd, psg_vy = -psg_zx / psg_vd;\n");
    s.append("      psg_zx = psg_vx; psg_zy = psg_vy;\n");
    s.append("    }\n");
    s.append("    else if (psg_view == 2) {\n");
    s.append("      if (!(fabsf(psg_zy) < 0.25f * PI) || fabsf(psg_zx) > 40.0f) { psg_keep = 0; psg_zx = 0.0f; psg_zy = 0.0f; }\n");
    s.append("      float psg_vd = coshf(2.0f * psg_zx) + cosf(2.0f * psg_zy);\n");
    s.append("      float psg_vx = sinhf(2.0f * psg_zx) / psg_vd, psg_vy = sinf(2.0f * psg_zy) / psg_vd;\n");
    s.append("      psg_zx = psg_vx; psg_zy = psg_vy;\n");
    s.append("    }\n");
    s.append("    float psg_zr2 = psg_zx * psg_zx + psg_zy * psg_zy;\n");
    s.append("    if (psg_zr2 >= 1.0f) psg_keep = 0;\n");
    s.append("    float psg_om = acoshf(cosf(PI / psg_q) / sinf(PI / psg_p));\n");
    s.append("    float psg_m = tanhf(psg_om / 2.0f);\n");
    s.append("    float psg_ec = (1.0f + psg_m * psg_m) / (2.0f * psg_m), psg_er = (1.0f - psg_m * psg_m) / (2.0f * psg_m);\n");
    s.append("    float psg_step = 2.0f * PI / psg_p;\n");
    s.append("    if (psg_cut && psg_keep) {\n");
    s.append("      float psg_gd = psg_gap / psg_R;\n");
    s.append("      float psg_r = sqrtf(psg_zr2);\n");
    s.append("      float psg_t = atan2f(psg_zy, psg_zx) - " + P + "cut_start;\n");
    s.append("      psg_t -= 2.0f * PI * floorf(psg_t / (2.0f * PI));\n");
    s.append("      float psg_w = " + P + "cut_width;\n");
    s.append("      if (psg_t >= psg_w) psg_keep = 0;\n");
    s.append("      if (psg_gd > 0.0f) {\n");
    s.append("        float psg_e1 = psg_t < 0.5f * PI ? psg_r * sinf(psg_t) : psg_r;\n");
    s.append("        float psg_e2 = (psg_w - psg_t) < 0.5f * PI ? psg_r * sinf(psg_w - psg_t) : psg_r;\n");
    s.append("        if (psg_e1 < psg_gd || psg_e2 < psg_gd) psg_keep = 0;\n");
    s.append("      }\n");
    s.append("      for (int psg_k = 0; psg_k < psg_p; psg_k++) {\n");
    s.append("        float psg_ex = psg_ec * cosf(psg_k * psg_step), psg_ey = psg_ec * sinf(psg_k * psg_step);\n");
    s.append("        if (hypotf(psg_zx - psg_ex, psg_zy - psg_ey) - psg_er < psg_gd) psg_keep = 0;\n");
    s.append("      }\n");
    s.append("    }\n");
    s.append("    int psg_ns = psg_mirrors ? 2 * psg_p : psg_p;\n");
    s.append("    int psg_s = (int) (psg_r3 * psg_ns);\n");
    s.append("    if (psg_s >= psg_ns) psg_s = psg_ns - 1;\n");
    s.append("    float psg_hx = psg_zx, psg_hy = (psg_s >= psg_p) ? -psg_zy : psg_zy;\n");
    s.append("    float psg_ha = (psg_s % psg_p) * psg_step, psg_hc = cosf(psg_ha), psg_hs = sinf(psg_ha);\n");
    s.append("    float psg_hzx = psg_hc * psg_hx - psg_hs * psg_hy, psg_hzy = psg_hs * psg_hx + psg_hc * psg_hy;\n");
    s.append("    float psg_wx, psg_wy;\n");
    s.append("    if (psg_view == 0) {\n");
    s.append("      float psg_wr = sqrtf(psg_r1), psg_wt = 2.0f * PI * psg_r2;\n");
    s.append("      psg_wx = psg_wr * cosf(psg_wt); psg_wy = psg_wr * sinf(psg_wt);\n");
    s.append("    }\n");
    s.append("    else {\n");
    s.append("      float psg_tx = " + P + "box_x0 + psg_r1 * (" + P + "box_x1 - " + P + "box_x0), psg_ty = " + P + "box_y0 + psg_r2 * (" + P + "box_y1 - " + P + "box_y0);\n");
    s.append("      if (psg_view == 1) {\n");
    s.append("        psg_tx = -psg_tx; psg_ty = -psg_ty;\n");
    s.append("        float psg_td = psg_tx * psg_tx + (psg_ty + 1.0f) * (psg_ty + 1.0f);\n");
    s.append("        psg_wx = (psg_tx * psg_tx + psg_ty * psg_ty + psg_ty) / psg_td; psg_wy = -psg_tx / psg_td;\n");
    s.append("      }\n");
    s.append("      else {\n");
    s.append("        float psg_tc = fmaxf(-40.0f, fminf(40.0f, psg_tx));\n");
    s.append("        float psg_td = coshf(2.0f * psg_tc) + cosf(2.0f * psg_ty);\n");
    s.append("        psg_wx = sinhf(2.0f * psg_tc) / psg_td; psg_wy = sinf(2.0f * psg_ty) / psg_td;\n");
    s.append("      }\n");
    s.append("    }\n");
    s.append("    {\n");
    s.append("      float psg_pnr = psg_wx - psg_pr, psg_pni = psg_wy - psg_pi, psg_pdr = 1.0f - (psg_pr * psg_wx + psg_pi * psg_wy), psg_pdi = -(psg_pr * psg_wy - psg_pi * psg_wx);\n");
    s.append("      float psg_pdd = psg_pdr * psg_pdr + psg_pdi * psg_pdi;\n");
    s.append("      float psg_pqx = (psg_pnr * psg_pdr + psg_pni * psg_pdi) / psg_pdd, psg_pqy = (psg_pni * psg_pdr - psg_pnr * psg_pdi) / psg_pdd;\n");
    s.append("      psg_wx = psg_pqx; psg_wy = psg_pqy;\n");
    s.append("    }\n");
    s.append("    float psg_gAr = 1.0f, psg_gAi = 0.0f, psg_gBr = 0.0f, psg_gBi = 0.0f, psg_gCr = 0.0f, psg_gCi = 0.0f, psg_gDr = 1.0f, psg_gDi = 0.0f;\n");
    s.append("    int psg_maxSteps = lroundf(" + P + "max_steps);\n");
    s.append("    int psg_inside = 0;\n");
    s.append("    for (int psg_it = 0; psg_it < psg_maxSteps && !psg_inside; psg_it++) {\n");
    s.append("      int psg_kk = -1;\n");
    s.append("      int psg_k0 = (int) floorf(atan2f(psg_wy, psg_wx) / psg_step + 0.5f);\n");
    s.append("      for (int psg_j = 0; psg_j < psg_p && psg_kk < 0; psg_j++) {\n");
    s.append("        int psg_k = ((psg_k0 + (psg_j % 2 == 0 ? psg_j / 2 : -(psg_j + 1) / 2)) % psg_p + psg_p) % psg_p;\n");
    s.append("        float psg_ex = psg_ec * cosf(psg_k * psg_step), psg_ey = psg_ec * sinf(psg_k * psg_step);\n");
    s.append("        float psg_fx = psg_wx - psg_ex, psg_fy = psg_wy - psg_ey;\n");
    s.append("        if (psg_fx * psg_fx + psg_fy * psg_fy < psg_er * psg_er) psg_kk = psg_k;\n");
    s.append("      }\n");
    s.append("      if (psg_kk < 0) {\n");
    s.append("        psg_inside = 1;\n");
    s.append("      }\n");
    s.append("      else {\n");
    s.append("        float psg_ca = cosf(-psg_kk * psg_step), psg_sa = sinf(-psg_kk * psg_step);\n");
    s.append("        float psg_ax = psg_ca * psg_wx - psg_sa * psg_wy, psg_ay = psg_sa * psg_wx + psg_ca * psg_wy;\n");
    s.append("        float psg_nr = psg_ax - psg_m, psg_ni = psg_ay, psg_dr = 1.0f - psg_m * psg_ax, psg_di = -psg_m * psg_ay;\n");
    s.append("        float psg_dd = psg_dr * psg_dr + psg_di * psg_di;\n");
    s.append("        float psg_ur = -(psg_nr * psg_dr + psg_ni * psg_di) / psg_dd, psg_ui = -(psg_ni * psg_dr - psg_nr * psg_di) / psg_dd;\n");
    s.append("        psg_nr = psg_ur + psg_m;\n");
    s.append("        psg_ni = psg_ui;\n");
    s.append("        psg_dr = psg_m * psg_ur + 1.0f;\n");
    s.append("        psg_di = psg_m * psg_ui;\n");
    s.append("        psg_dd = psg_dr * psg_dr + psg_di * psg_di;\n");
    s.append("        psg_wx = (psg_nr * psg_dr + psg_ni * psg_di) / psg_dd;\n");
    s.append("        psg_wy = (psg_ni * psg_dr - psg_nr * psg_di) / psg_dd;\n");
    s.append("        float psg_e = 0.5f * psg_kk * psg_step, psg_ec2 = cosf(psg_e), psg_es = sinf(psg_e);\n");
    s.append("        float psg_b00 = -(1.0f + psg_m * psg_m), psg_b01 = 2.0f * psg_m, psg_b10 = -2.0f * psg_m, psg_b11 = 1.0f + psg_m * psg_m;\n");
    s.append("        float psg_mAr = psg_ec2 * psg_b00, psg_mAi = psg_es * psg_b00, psg_mBr = psg_ec2 * psg_b01, psg_mBi = psg_es * psg_b01;\n");
    s.append("        float psg_mCr = psg_ec2 * psg_b10, psg_mCi = -psg_es * psg_b10, psg_mDr = psg_ec2 * psg_b11, psg_mDi = -psg_es * psg_b11;\n");
    s.append("        float psg_nAr = psg_gAr * psg_mAr - psg_gAi * psg_mAi + psg_gBr * psg_mCr - psg_gBi * psg_mCi, psg_nAi = psg_gAr * psg_mAi + psg_gAi * psg_mAr + psg_gBr * psg_mCi + psg_gBi * psg_mCr;\n");
    s.append("        float psg_nBr = psg_gAr * psg_mBr - psg_gAi * psg_mBi + psg_gBr * psg_mDr - psg_gBi * psg_mDi, psg_nBi = psg_gAr * psg_mBi + psg_gAi * psg_mBr + psg_gBr * psg_mDi + psg_gBi * psg_mDr;\n");
    s.append("        float psg_nCr = psg_gCr * psg_mAr - psg_gCi * psg_mAi + psg_gDr * psg_mCr - psg_gDi * psg_mCi, psg_nCi = psg_gCr * psg_mAi + psg_gCi * psg_mAr + psg_gDr * psg_mCi + psg_gDi * psg_mCr;\n");
    s.append("        float psg_nDr = psg_gCr * psg_mBr - psg_gCi * psg_mBi + psg_gDr * psg_mDr - psg_gDi * psg_mDi, psg_nDi = psg_gCr * psg_mBi + psg_gCi * psg_mBr + psg_gDr * psg_mDi + psg_gDi * psg_mDr;\n");
    s.append("        float psg_sc = 1.0f / sqrtf(psg_nAr * psg_nAr + psg_nAi * psg_nAi + psg_nBr * psg_nBr + psg_nBi * psg_nBi + 1.0e-30f);\n");
    s.append("        psg_gAr = psg_nAr * psg_sc; psg_gAi = psg_nAi * psg_sc; psg_gBr = psg_nBr * psg_sc; psg_gBi = psg_nBi * psg_sc;\n");
    s.append("        psg_gCr = psg_nCr * psg_sc; psg_gCi = psg_nCi * psg_sc; psg_gDr = psg_nDr * psg_sc; psg_gDi = psg_nDi * psg_sc;\n");
    s.append("      }\n");
    s.append("    }\n");
    s.append("    if (!psg_inside) psg_keep = 0;\n");
    s.append("    float psg_nr2 = psg_gAr * psg_hzx - psg_gAi * psg_hzy + psg_gBr, psg_ni2 = psg_gAr * psg_hzy + psg_gAi * psg_hzx + psg_gBi;\n");
    s.append("    float psg_dr2 = psg_gCr * psg_hzx - psg_gCi * psg_hzy + psg_gDr, psg_di2 = psg_gCr * psg_hzy + psg_gCi * psg_hzx + psg_gDi;\n");
    s.append("    float psg_dd2 = psg_dr2 * psg_dr2 + psg_di2 * psg_di2;\n");
    s.append("    float psg_hox = (psg_nr2 * psg_dr2 + psg_ni2 * psg_di2) / psg_dd2, psg_hoy = (psg_ni2 * psg_dr2 - psg_nr2 * psg_di2) / psg_dd2;\n");
    s.append("    {\n");
    s.append("      float psg_anr = psg_hox + psg_pr, psg_ani = psg_hoy + psg_pi, psg_adr = psg_pr * psg_hox + psg_pi * psg_hoy + 1.0f, psg_adi = psg_pr * psg_hoy - psg_pi * psg_hox;\n");
    s.append("      float psg_add = psg_adr * psg_adr + psg_adi * psg_adi;\n");
    s.append("      float psg_apx = (psg_anr * psg_adr + psg_ani * psg_adi) / psg_add, psg_apy = (psg_ani * psg_adr - psg_anr * psg_adi) / psg_add;\n");
    s.append("      psg_hox = psg_apx; psg_hoy = psg_apy;\n");
    s.append("    }\n");
    s.append("    if (psg_view == 1) {\n");
    s.append("      float psg_vd = (1.0f - psg_hox) * (1.0f - psg_hox) + psg_hoy * psg_hoy;\n");
    s.append("      float psg_vx = psg_hoy / psg_vd, psg_vy = -(psg_hox - psg_hox * psg_hox - psg_hoy * psg_hoy) / psg_vd;\n");
    s.append("      psg_hox = psg_vx; psg_hoy = psg_vy;\n");
    s.append("    }\n");
    s.append("    else if (psg_view == 2) {\n");
    s.append("      float psg_vx = 0.25f * logf(((1.0f + psg_hox) * (1.0f + psg_hox) + psg_hoy * psg_hoy) / ((1.0f - psg_hox) * (1.0f - psg_hox) + psg_hoy * psg_hoy));\n");
    s.append("      float psg_vy = 0.5f * (atan2f(psg_hoy, 1.0f + psg_hox) - atan2f(-psg_hoy, 1.0f - psg_hox));\n");
    s.append("      psg_hox = psg_vx; psg_hoy = psg_vy;\n");
    s.append("    }\n");
    s.append("    psg_hox *= psg_R; psg_hoy *= psg_R;\n");
    s.append("    psg_ox = psg_cx + psg_cr * psg_hox - psg_sr * psg_hoy;\n");
    s.append("    psg_oy = psg_cy + psg_sr * psg_hox + psg_cr * psg_hoy;\n");
    s.append("  }\n");
    // ---- mode 3: polyhedral
    s.append("  else {\n");
    s.append("    float psg_ct = cosf(" + P + "tilt * PI / 180.0f), psg_st = sinf(" + P + "tilt * PI / 180.0f);\n");
    s.append("    float psg_q0 = psg_cr, psg_q1 = -psg_sr, psg_q2 = 0.0f, psg_q3 = psg_ct * psg_sr, psg_q4 = psg_ct * psg_cr, psg_q5 = -psg_st, psg_q6 = psg_st * psg_sr, psg_q7 = psg_st * psg_cr, psg_q8 = psg_ct;\n");
    s.append("    float psg_dx = __px - psg_cx, psg_dy = __py - psg_cy, psg_dz = __pz;\n");
    s.append("    float psg_lx = psg_q0 * psg_dx + psg_q3 * psg_dy + psg_q6 * psg_dz, psg_ly = psg_q1 * psg_dx + psg_q4 * psg_dy + psg_q7 * psg_dz, psg_lz = psg_q2 * psg_dx + psg_q5 * psg_dy + psg_q8 * psg_dz;\n");
    s.append("    int psg_sp0 = lroundf(" + P + "poly_perms), psg_sp1 = lroundf(" + P + "poly_signs), psg_sp2 = lroundf(" + P + "poly_cosets), psg_sp3 = lroundf(" + P + "poly_inv);\n");
    s.append("    int psg_order = psg_sp0 * (psg_sp1 == 1 ? 8 : 4) * psg_sp2 * psg_sp3;\n");
    s.append("    float psg_g[9];\n");
    s.append("    float psg_phi = 1.6180339887498949f, psg_nn = sqrtf(1.0f + psg_phi * psg_phi);\n");
    s.append("    float psg_ay5 = 1.0f / psg_nn, psg_az5 = psg_phi / psg_nn;\n");
    s.append("    int psg_kstart = psg_cut ? 1 : psg_order;\n");
    s.append("    float psg_l2 = psg_lx * psg_lx + psg_ly * psg_ly + psg_lz * psg_lz;\n");
    s.append("    float psg_rx = " + P + "poly_ref_x, psg_ry = " + P + "poly_ref_y, psg_rz = " + P + "poly_ref_z;\n");
    // the loop runs over the cut test (k = 1 .. order - 1) and then once more for the chosen element (k = order)
    s.append("    int psg_kc = (int) (psg_r1 * psg_order);\n");
    s.append("    if (psg_kc >= psg_order) psg_kc = psg_order - 1;\n");
    s.append("    for (int psg_it = psg_kstart; psg_it <= psg_order; psg_it++) {\n");
    s.append("      int psg_k = psg_it < psg_order ? psg_it : psg_kc;\n");
    s.append("      int psg_ns = psg_sp1 == 1 ? 8 : 4;\n");
    s.append("      int psg_s = psg_k % psg_ns; psg_k /= psg_ns;\n");
    s.append("      int psg_pp = psg_k % psg_sp0; psg_k /= psg_sp0;\n");
    s.append("      int psg_j = psg_k % psg_sp2; psg_k /= psg_sp2;\n");
    s.append("      int psg_inv = psg_k;\n");
    s.append("      int psg_bits;\n");
    s.append("      if (psg_sp1 == 1) psg_bits = psg_s;\n");
    s.append("      else if (psg_sp1 == 0 || psg_pp < 3) psg_bits = psg_s == 0 ? 0 : (psg_s == 1 ? 3 : (psg_s == 2 ? 5 : 6));\n");
    s.append("      else psg_bits = psg_s == 0 ? 1 : (psg_s == 1 ? 2 : (psg_s == 2 ? 4 : 7));\n");
    s.append("      int psg_c0 = psg_pp == 0 || psg_pp == 4 ? 0 : (psg_pp == 1 || psg_pp == 3 ? 1 : 2);\n");
    s.append("      int psg_c1 = psg_pp == 0 || psg_pp == 5 ? 1 : (psg_pp == 1 || psg_pp == 4 ? 2 : 0);\n");
    s.append("      int psg_c2 = psg_pp == 0 || psg_pp == 3 ? 2 : (psg_pp == 1 || psg_pp == 5 ? 0 : 1);\n");
    s.append("      float psg_e = psg_inv == 0 ? 1.0f : -1.0f;\n");
    s.append("      float psg_s0 = (psg_bits & 1) ? -psg_e : psg_e, psg_s1 = (psg_bits & 2) ? -psg_e : psg_e, psg_s2 = (psg_bits & 4) ? -psg_e : psg_e;\n");
    s.append("      float psg_ang = 2.0f * PI * psg_j / 5.0f, psg_ca = cosf(psg_ang), psg_sa = sinf(psg_ang), psg_t = 1.0f - psg_ca;\n");
    s.append("      float psg_r5[9];\n");
    s.append("      psg_r5[0] = psg_ca; psg_r5[1] = -psg_sa * psg_az5; psg_r5[2] = psg_sa * psg_ay5;\n");
    s.append("      psg_r5[3] = psg_sa * psg_az5; psg_r5[4] = psg_t * psg_ay5 * psg_ay5 + psg_ca; psg_r5[5] = psg_t * psg_ay5 * psg_az5;\n");
    s.append("      psg_r5[6] = -psg_sa * psg_ay5; psg_r5[7] = psg_t * psg_ay5 * psg_az5; psg_r5[8] = psg_t * psg_az5 * psg_az5 + psg_ca;\n");
    s.append("      for (int psg_col = 0; psg_col < 3; psg_col++) {\n");
    s.append("        psg_g[psg_col] = psg_s0 * psg_r5[3 * psg_c0 + psg_col];\n");
    s.append("        psg_g[3 + psg_col] = psg_s1 * psg_r5[3 * psg_c1 + psg_col];\n");
    s.append("        psg_g[6 + psg_col] = psg_s2 * psg_r5[3 * psg_c2 + psg_col];\n");
    s.append("      }\n");
    s.append("      if (psg_it < psg_order) {\n");
    s.append("        float psg_wx = psg_rx - (psg_g[0] * psg_rx + psg_g[1] * psg_ry + psg_g[2] * psg_rz);\n");
    s.append("        float psg_wy = psg_ry - (psg_g[3] * psg_rx + psg_g[4] * psg_ry + psg_g[5] * psg_rz);\n");
    s.append("        float psg_wz = psg_rz - (psg_g[6] * psg_rx + psg_g[7] * psg_ry + psg_g[8] * psg_rz);\n");
    s.append("        float psg_wl = sqrtf(psg_wx * psg_wx + psg_wy * psg_wy + psg_wz * psg_wz);\n");
    s.append("        if (psg_wl >= 1.0e-6f) {\n");
    s.append("          float psg_diff = 2.0f * (psg_lx * psg_wx + psg_ly * psg_wy + psg_lz * psg_wz);\n");
    s.append("          if (psg_diff < -1.0e-6f * sqrtf(psg_l2) * psg_wl || (psg_gap > 0.0f && psg_diff < 2.0f * psg_gap * psg_wl)) psg_keep = 0;\n");
    s.append("        }\n");
    s.append("      }\n");
    s.append("    }\n");
    s.append("    float psg_gx = psg_g[0] * psg_lx + psg_g[1] * psg_ly + psg_g[2] * psg_lz;\n");
    s.append("    float psg_gy = psg_g[3] * psg_lx + psg_g[4] * psg_ly + psg_g[5] * psg_lz;\n");
    s.append("    float psg_gz = psg_g[6] * psg_lx + psg_g[7] * psg_ly + psg_g[8] * psg_lz;\n");
    s.append("    psg_ox = psg_cx + psg_q0 * psg_gx + psg_q1 * psg_gy + psg_q2 * psg_gz;\n");
    s.append("    psg_oy = psg_cy + psg_q3 * psg_gx + psg_q4 * psg_gy + psg_q5 * psg_gz;\n");
    s.append("    psg_oz = psg_q6 * psg_gx + psg_q7 * psg_gy + psg_q8 * psg_gz;\n");
    s.append("  }\n");
    // ---- result; cut-away points are moved far off screen
    s.append("  if (psg_keep) {\n");
    s.append("    __px = psg_ox;\n");
    s.append("    __py = psg_oy;\n");
    s.append("    __pz = psg_oz;\n");
    s.append("  }\n");
    s.append("  else {\n");
    s.append("    __px = 1.0e9f;\n");
    s.append("    __py = 1.0e9f;\n");
    s.append("  }\n");
    s.append("}\n");
    return s.toString();
  }

  // ---------------------------------------------------------------------------------------------

  @Override
  public String[] getParameterNames() {
    return paramNames;
  }

  @Override
  public Object[] getParameterValues() {
    Object[] res = new Object[v.length];
    for (int i = 0; i < v.length; i++) {
      res[i] = Double.valueOf(v[i]);
    }
    return res;
  }

  @Override
  public void setParameter(String pName, double pValue) {
    for (int i = 0; i < paramNames.length; i++) {
      if (paramNames[i].equalsIgnoreCase(pName)) {
        v[i] = pValue;
        return;
      }
    }
    throw new IllegalArgumentException(pName);
  }

  @Override
  public String getName() {
    return NAME;
  }

  /**
   * Copied directly: the variation is only made by FAFlameWriter for the GPU and is not registered in
   * VariationFuncList (so it does not appear in the editor's variation list, and VariationFuncList, where
   * your own variations are registered, stays unchanged).
   */
  @Override
  public VariationFunc makeCopy() {
    PostSymmetryGroupWFFunc c = new PostSymmetryGroupWFFunc();
    System.arraycopy(v, 0, c.v, 0, v.length);
    return c;
  }

  @Override
  public int getPriority() {
    return 1;
  }

  @Override
  public void init(FlameTransformationContext pContext, Layer pLayer, XForm pXForm, double pAmount) {
    // nothing to precompute: configure() has done it
  }

  @Override
  public VariationFuncType[] getVariationTypes() {
    return new VariationFuncType[] { VariationFuncType.VARTYPE_2D, VariationFuncType.VARTYPE_POST, VariationFuncType.VARTYPE_SUPPORTS_GPU };
  }
}
