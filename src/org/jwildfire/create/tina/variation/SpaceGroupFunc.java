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

import org.jwildfire.create.tina.base.Layer;
import org.jwildfire.create.tina.base.XForm;
import org.jwildfire.create.tina.base.XYZPoint;

/**
 * space_group v1.0: the 230 crystallographic space groups as a 3D variation. Self-contained (the group
 * tables are built in), so it also runs in custom_wf_full.
 *
 * <b>Groups.</b> Every symmetry operation (W, w) of the conventional cell, centring translations included, in
 * the standard settings of the International Tables (spglib's default settings: monoclinic unique axis b,
 * origin choice 1, rhombohedral groups on hexagonal axes). Each operation is 4 characters in OPS: the rotation
 * (index into ROTATIONS, as char '0' + index) and the translation in twelfths along a, b and c.
 *
 * <b>Cell.</b> a = cell_a along x, b = a * b_ratio in the x-y plane, c = a * c_ratio, with the angles of the
 * crystal system: triclinic alpha = beta = gamma = angle, monoclinic beta = angle, hexagonal and trigonal
 * gamma = 120, tetragonal b = a, cubic b = c = a (the ratios and the angle are used only where the system
 * leaves them free). rot_x, rot_y, rot_z turn the crystal (degrees, applied in that order).
 *
 * <b>Modes</b> (f = fractional coordinates of the input point in the turned crystal frame):
 * <ul>
 * <li>0 copy: a random operation and a random cell of a block of cells_a x cells_b x cells_c cells around
 * the origin: f' = W f + w + t. For a final transform (like the space-group post symmetry), or a transform
 * of a small weight.</li>
 * <li>1 crystal: as copy, then wrapped into the block (fractional coordinates modulo the block, which runs
 * from -cells/2 to cells/2 on each axis): bounded, so it can sit in ordinary transforms of a chain.</li>
 * <li>2 fold: deterministic. The point goes to its copy (any operation, any lattice translation) nearest to
 * the reference point (ref_a, ref_b, ref_c, fractional): a fold into the Dirichlet cell of the reference,
 * a fundamental domain of the group. Like a kaleidoscopic IFS fold, for crystal-symmetric 3D fractals.</li>
 * <li>3 cut: points outside that Dirichlet cell are hidden, the others copied as in mode 0, so the copies
 * fill space without overlapping (like Cut for the post symmetry). gap hides points within gap / 2 of the
 * cell's faces.</li>
 * </ul>
 * Afterwards: out = scale * (map) + (off_x, off_y, off_z), times the variation amount.
 *
 * <b>Nearest copies</b> (fold, cut): one representative operation per rotation (operations with the same
 * rotation differ by a translation of the lattice including the centring), and the primitive lattice
 * (P, A, B, C, I, F, R centring) LLL-reduced; for each representative the nearest lattice translate is the
 * rounded one or one of its 26 neighbours in the reduced basis.
 *
 * <b>direct_color</b>: 1 = by operation (the rotation part, i.e. the point-group element), 2 = by cell,
 * 3 = both; dc_blend mixes it with the incoming colour (1 = replace).
 */
public class SpaceGroupFunc extends VariationFunc {
  private static final long serialVersionUID = 1L;

  private static final String PARAM_GROUP = "group";
  private static final String PARAM_MODE = "mode";
  private static final String PARAM_CELL_A = "cell_a";
  private static final String PARAM_B_RATIO = "b_ratio";
  private static final String PARAM_C_RATIO = "c_ratio";
  private static final String PARAM_ANGLE = "angle";
  private static final String PARAM_CELLS_A = "cells_a";
  private static final String PARAM_CELLS_B = "cells_b";
  private static final String PARAM_CELLS_C = "cells_c";
  private static final String PARAM_REF_A = "ref_a";
  private static final String PARAM_REF_B = "ref_b";
  private static final String PARAM_REF_C = "ref_c";
  private static final String PARAM_GAP = "gap";
  private static final String PARAM_ROT_X = "rot_x";
  private static final String PARAM_ROT_Y = "rot_y";
  private static final String PARAM_ROT_Z = "rot_z";
  private static final String PARAM_SCALE = "scale";
  private static final String PARAM_OFF_X = "off_x";
  private static final String PARAM_OFF_Y = "off_y";
  private static final String PARAM_OFF_Z = "off_z";
  private static final String PARAM_DIRECT_COLOR = "direct_color";
  private static final String PARAM_DC_BLEND = "dc_blend";

  private static final String[] paramNames = { PARAM_GROUP, PARAM_MODE, PARAM_CELL_A, PARAM_B_RATIO, PARAM_C_RATIO, PARAM_ANGLE, PARAM_CELLS_A, PARAM_CELLS_B, PARAM_CELLS_C,
      PARAM_REF_A, PARAM_REF_B, PARAM_REF_C, PARAM_GAP, PARAM_ROT_X, PARAM_ROT_Y, PARAM_ROT_Z, PARAM_SCALE, PARAM_OFF_X, PARAM_OFF_Y, PARAM_OFF_Z, PARAM_DIRECT_COLOR,
      PARAM_DC_BLEND };

  public static final int MODE_COPY = 0;
  public static final int MODE_CRYSTAL = 1;
  public static final int MODE_FOLD = 2;
  public static final int MODE_CUT = 3;

  private int group = 225;
  private int mode = MODE_COPY;
  private double cell_a = 1.0;
  private double b_ratio = 1.0;
  private double c_ratio = 1.0;
  private double angle = 100.0;
  private int cells_a = 3;
  private int cells_b = 3;
  private int cells_c = 3;
  private double ref_a = 0.13;
  private double ref_b = 0.07;
  private double ref_c = 0.03;
  private double gap = 0.0;
  private double rot_x = 0.0;
  private double rot_y = 0.0;
  private double rot_z = 0.0;
  private double scale = 1.0;
  private double off_x = 0.0;
  private double off_y = 0.0;
  private double off_z = 0.0;
  private int direct_color = 0;
  private double dc_blend = 1.0;

  // ---------------------------------------------------------------------------------------------------
  // tables built by init()
  /** all operations {W (9), w (3)} in fractional coordinates; the index of their rotation class */
  private transient double[][] _ops;
  private transient int[] _opClass;
  /** one representative per rotation: cartesian x -> A x + b (crystal frame) */
  private transient double[][] _repA, _repB;
  private transient int _nRep;
  /** index of the identity representative */
  private transient int _idRep;
  /** cell vectors as columns of M (row-major), its inverse */
  private transient double[] _m, _mi;
  /** LLL-reduced basis of the translation lattice (columns), its inverse */
  private transient double[] _u, _ui;
  /** reference point (cartesian, crystal frame) */
  private transient double _rx, _ry, _rz;
  /** crystal rotation (row-major) */
  private transient double[] _rot;
  private transient int _na, _nb, _nc, _la, _lb, _lc;
  private transient int _mode;
  private transient boolean _ready;
  /** scratch: result of nearest() */
  private transient double[] _q = new double[3];
  private transient int _nearRep;
  private transient double _nearD2;

  @Override
  public void init(FlameTransformationContext pContext, Layer pLayer, XForm pXForm, double pAmount) {
    build();
  }

  /** builds the tables for the current parameters (public for tests) */
  public void build() {
    int g = group < 1 ? 1 : (group > 230 ? 230 : group);
    _mode = mode < 0 ? 0 : (mode > 3 ? 3 : mode);
    _m = cellVectors(g, cell_a, b_ratio, c_ratio, angle);
    _mi = new double[9];
    invert(_m, _mi);
    _ops = operations(g);
    int n = _ops.length;
    // representatives: one operation per rotation (the identity: the one with zero translation)
    _opClass = new int[n];
    int[] repOf = new int[n];
    _nRep = 0;
    _idRep = -1;
    for (int i = 0; i < n; i++) {
      int found = -1;
      for (int j = 0; j < _nRep; j++) {
        if (sameRotation(_ops[repOf[j]], _ops[i])) {
          found = j;
          break;
        }
      }
      if (found < 0) {
        repOf[_nRep] = i;
        found = _nRep++;
      }
      _opClass[i] = found;
      if (isIdentityRotation(_ops[i]) && Math.abs(_ops[i][9]) + Math.abs(_ops[i][10]) + Math.abs(_ops[i][11]) < 1.0e-12) {
        repOf[found] = i;
        _idRep = found;
      }
    }
    // the translation lattice: the conventional cell with the centring translations
    double[] pf = primitiveFractional(_ops);
    boolean primitiveOk = pf != null;
    if (!primitiveOk) {
      // (not expected) fall back to the conventional lattice with every operation as its own representative
      pf = new double[] { 1, 0, 0, 0, 1, 0, 0, 0, 1 };
      _nRep = n;
      for (int i = 0; i < n; i++) {
        repOf[i] = i;
        _opClass[i] = i;
        if (isIdentityRotation(_ops[i]) && Math.abs(_ops[i][9]) + Math.abs(_ops[i][10]) + Math.abs(_ops[i][11]) < 1.0e-12) {
          _idRep = i;
        }
      }
    }
    double[] p = mul(_m, pf);
    _u = new double[9];
    reducedBasis(p, _u);
    _ui = new double[9];
    invert(_u, _ui);
    _repA = new double[_nRep][];
    _repB = new double[_nRep][];
    for (int j = 0; j < _nRep; j++) {
      double[] o = _ops[repOf[j]];
      double[] w = { o[0], o[1], o[2], o[3], o[4], o[5], o[6], o[7], o[8] };
      _repA[j] = mul(mul(_m, w), _mi);
      _repB[j] = new double[] { _m[0] * o[9] + _m[1] * o[10] + _m[2] * o[11], _m[3] * o[9] + _m[4] * o[10] + _m[5] * o[11], _m[6] * o[9] + _m[7] * o[10] + _m[8] * o[11] };
    }
    // reference point: nudged off the symmetry elements (another copy of it closer than 0.01 a)
    double alen = Math.abs(_m[0]);
    double fa = ref_a, fb = ref_b, fc = ref_c;
    for (int attempt = 0; attempt < 64; attempt++) {
      _rx = _m[0] * fa + _m[1] * fb + _m[2] * fc;
      _ry = _m[3] * fa + _m[4] * fb + _m[5] * fc;
      _rz = _m[6] * fa + _m[7] * fb + _m[8] * fc;
      if (minSelfDistance() > 0.01 * alen) {
        break;
      }
      fa += 0.0131;
      fb += 0.0073;
      fc += 0.0037;
    }
    // crystal rotation R = Rz Ry Rx
    double ax = Math.toRadians(rot_x), ay = Math.toRadians(rot_y), az = Math.toRadians(rot_z);
    double[] rx = { 1, 0, 0, 0, Math.cos(ax), -Math.sin(ax), 0, Math.sin(ax), Math.cos(ax) };
    double[] ry = { Math.cos(ay), 0, Math.sin(ay), 0, 1, 0, -Math.sin(ay), 0, Math.cos(ay) };
    double[] rz = { Math.cos(az), -Math.sin(az), 0, Math.sin(az), Math.cos(az), 0, 0, 0, 1 };
    _rot = mul(rz, mul(ry, rx));
    _na = clampCells(cells_a);
    _nb = clampCells(cells_b);
    _nc = clampCells(cells_c);
    _la = -(_na / 2);
    _lb = -(_nb / 2);
    _lc = -(_nc / 2);
    _q = new double[3];
    _ready = true;
  }

  private static int clampCells(int pN) {
    return pN < 1 ? 1 : (pN > 64 ? 64 : pN);
  }

  @Override
  public void transform(FlameTransformationContext pContext, XForm pXForm, XYZPoint pAffineTP, XYZPoint pVarTP, double pAmount) {
    if (!_ready) {
      build();
    }
    double[] r = _rot;
    double px = pAffineTP.x, py = pAffineTP.y, pz = pAffineTP.z;
    // into the crystal frame: u = R^T p
    double ux = r[0] * px + r[3] * py + r[6] * pz;
    double uy = r[1] * px + r[4] * py + r[7] * pz;
    double uz = r[2] * px + r[5] * py + r[8] * pz;
    double qx, qy, qz;
    int cls;
    boolean hide = false;
    if (_mode == MODE_FOLD) {
      nearest(ux, uy, uz);
      qx = _q[0];
      qy = _q[1];
      qz = _q[2];
      cls = _nearRep;
    }
    else {
      if (_mode == MODE_CUT && !inCell(ux, uy, uz)) {
        hide = true;
      }
      if (hide) {
        qx = ux;
        qy = uy;
        qz = uz;
        cls = _idRep;
      }
      else {
        double[] mi = _mi, m = _m;
        double f1 = mi[0] * ux + mi[1] * uy + mi[2] * uz;
        double f2 = mi[3] * ux + mi[4] * uy + mi[5] * uz;
        double f3 = mi[6] * ux + mi[7] * uy + mi[8] * uz;
        int k = (int) (pContext.random() * _ops.length);
        if (k >= _ops.length) {
          k = _ops.length - 1;
        }
        double[] o = _ops[k];
        double g1 = o[0] * f1 + o[1] * f2 + o[2] * f3 + o[9];
        double g2 = o[3] * f1 + o[4] * f2 + o[5] * f3 + o[10];
        double g3 = o[6] * f1 + o[7] * f2 + o[8] * f3 + o[11];
        g1 += _la + Math.min(_na - 1, (int) (pContext.random() * _na));
        g2 += _lb + Math.min(_nb - 1, (int) (pContext.random() * _nb));
        g3 += _lc + Math.min(_nc - 1, (int) (pContext.random() * _nc));
        if (_mode == MODE_CRYSTAL) {
          g1 = wrap(g1, -0.5 * _na, _na);
          g2 = wrap(g2, -0.5 * _nb, _nb);
          g3 = wrap(g3, -0.5 * _nc, _nc);
        }
        qx = m[0] * g1 + m[1] * g2 + m[2] * g3;
        qy = m[3] * g1 + m[4] * g2 + m[5] * g3;
        qz = m[6] * g1 + m[7] * g2 + m[8] * g3;
        cls = _opClass[k];
      }
    }
    // back to the world, scale and offset
    double ox = scale * (r[0] * qx + r[1] * qy + r[2] * qz) + off_x;
    double oy = scale * (r[3] * qx + r[4] * qy + r[5] * qz) + off_y;
    double oz = scale * (r[6] * qx + r[7] * qy + r[8] * qz) + off_z;
    pVarTP.x += pAmount * ox;
    pVarTP.y += pAmount * oy;
    pVarTP.z += pAmount * oz;
    if (_mode == MODE_CUT) {
      // JWildfire carries doHide into the next iteration: always set it in this mode
      pVarTP.doHide = hide;
    }
    if (direct_color > 0 && !hide) {
      double c;
      double opc = (cls + 0.5) / _nRep;
      if (direct_color == 1) {
        c = opc;
      }
      else {
        double[] mi = _mi;
        int c1 = (int) Math.floor(mi[0] * qx + mi[1] * qy + mi[2] * qz + 1.0e-9);
        int c2 = (int) Math.floor(mi[3] * qx + mi[4] * qy + mi[5] * qz + 1.0e-9);
        int c3 = (int) Math.floor(mi[6] * qx + mi[7] * qy + mi[8] * qz + 1.0e-9);
        double h = hash01(c1, c2, c3);
        c = direct_color == 2 ? h : frac(opc + 0.61803398875 * h);
      }
      double col = pAffineTP.color + dc_blend * (c - pAffineTP.color);
      pVarTP.color = col < 0.0 ? 0.0 : (col > 1.0 ? 1.0 : col);
    }
  }

  private static double wrap(double v, double lo, int n) {
    return v - n * Math.floor((v - lo) / n);
  }

  private static double frac(double v) {
    return v - Math.floor(v);
  }

  private static double hash01(int a, int b, int c) {
    int h = a * 73856093 ^ b * 19349663 ^ c * 83492791;
    h ^= h >>> 13;
    h *= 0x5bd1e995;
    h ^= h >>> 15;
    return (h & 0x7fffffff) / 2147483648.0;
  }

  /**
   * The copy of u (crystal frame) nearest to the reference point: into _q, its representative into _nearRep,
   * its squared distance to the reference into _nearD2. Ties go to the lowest representative, the identity
   * (with no translation) first.
   */
  public void nearest(double ux, double uy, double uz) {
    double[] u = _u, ui = _ui;
    double best = Double.MAX_VALUE;
    double bx = ux, by = uy, bz = uz;
    int bestRep = _idRep;
    // the identity without translation first, so that points of the cell (and its faces) stay where they are
    {
      double dx = ux - _rx, dy = uy - _ry, dz = uz - _rz;
      best = dx * dx + dy * dy + dz * dz;
    }
    double tol = 1.0e-12 * (u[0] * u[0] + u[3] * u[3] + u[6] * u[6]);
    for (int j = 0; j < _nRep; j++) {
      double[] a = _repA[j], b = _repB[j];
      double cx = a[0] * ux + a[1] * uy + a[2] * uz + b[0];
      double cy = a[3] * ux + a[4] * uy + a[5] * uz + b[1];
      double cz = a[6] * ux + a[7] * uy + a[8] * uz + b[2];
      // translation t with c + t nearest to the reference: d = ref - c in the reduced basis, rounded
      double dx = _rx - cx, dy = _ry - cy, dz = _rz - cz;
      double t1 = Math.rint(ui[0] * dx + ui[1] * dy + ui[2] * dz);
      double t2 = Math.rint(ui[3] * dx + ui[4] * dy + ui[5] * dz);
      double t3 = Math.rint(ui[6] * dx + ui[7] * dy + ui[8] * dz);
      for (int i1 = -1; i1 <= 1; i1++) {
        double a1 = t1 + i1;
        for (int i2 = -1; i2 <= 1; i2++) {
          double a2 = t2 + i2;
          for (int i3 = -1; i3 <= 1; i3++) {
            double a3 = t3 + i3;
            double ex = cx + u[0] * a1 + u[1] * a2 + u[2] * a3;
            double ey = cy + u[3] * a1 + u[4] * a2 + u[5] * a3;
            double ez = cz + u[6] * a1 + u[7] * a2 + u[8] * a3;
            double fx = ex - _rx, fy = ey - _ry, fz = ez - _rz;
            double d2 = fx * fx + fy * fy + fz * fz;
            if (d2 < best - tol) {
              best = d2;
              bx = ex;
              by = ey;
              bz = ez;
              bestRep = j;
            }
          }
        }
      }
    }
    _q[0] = bx;
    _q[1] = by;
    _q[2] = bz;
    _nearRep = bestRep;
    _nearD2 = best;
  }

  /** whether u (crystal frame) lies in the Dirichlet cell of the reference (faces included), with the gap */
  public boolean inCell(double ux, double uy, double uz) {
    double[] u = _u, ui = _ui;
    double dx0 = ux - _rx, dy0 = uy - _ry, dz0 = uz - _rz;
    double d0 = dx0 * dx0 + dy0 * dy0 + dz0 * dz0;
    double scale2 = u[0] * u[0] + u[3] * u[3] + u[6] * u[6];
    double g = Math.max(0.0, gap);
    for (int j = 0; j < _nRep; j++) {
      double[] a = _repA[j], b = _repB[j];
      double cx = a[0] * ux + a[1] * uy + a[2] * uz + b[0];
      double cy = a[3] * ux + a[4] * uy + a[5] * uz + b[1];
      double cz = a[6] * ux + a[7] * uy + a[8] * uz + b[2];
      // the matching copy of the reference: g(ref) for the same operation, to measure the face distance
      double sx = a[0] * _rx + a[1] * _ry + a[2] * _rz + b[0];
      double sy = a[3] * _rx + a[4] * _ry + a[5] * _rz + b[1];
      double sz = a[6] * _rx + a[7] * _ry + a[8] * _rz + b[2];
      double dx = _rx - cx, dy = _ry - cy, dz = _rz - cz;
      double t1 = Math.rint(ui[0] * dx + ui[1] * dy + ui[2] * dz);
      double t2 = Math.rint(ui[3] * dx + ui[4] * dy + ui[5] * dz);
      double t3 = Math.rint(ui[6] * dx + ui[7] * dy + ui[8] * dz);
      for (int i1 = -1; i1 <= 1; i1++) {
        double a1 = t1 + i1;
        for (int i2 = -1; i2 <= 1; i2++) {
          double a2 = t2 + i2;
          for (int i3 = -1; i3 <= 1; i3++) {
            double a3 = t3 + i3;
            double tx = u[0] * a1 + u[1] * a2 + u[2] * a3, ty = u[3] * a1 + u[4] * a2 + u[5] * a3, tz = u[6] * a1 + u[7] * a2 + u[8] * a3;
            // |g(ref) + t - ref|: the distance between the two reference copies whose bisector is the face
            double qx = sx + tx - _rx, qy = sy + ty - _ry, qz = sz + tz - _rz;
            double q2 = qx * qx + qy * qy + qz * qz;
            if (q2 < 1.0e-18 * scale2) {
              continue; // the identity
            }
            double fx = cx + tx - _rx, fy = cy + ty - _ry, fz = cz + tz - _rz;
            double diff = fx * fx + fy * fy + fz * fz - d0;
            // diff = 2 |g ref - ref| * (distance of u from the face): ties (u on a face) are kept
            if (diff < -1.0e-12 * scale2 || (g > 0.0 && diff < g * Math.sqrt(q2))) {
              return false;
            }
          }
        }
      }
    }
    return true;
  }

  /** the smallest distance from the reference to another of its copies */
  private double minSelfDistance() {
    double[] u = _u, ui = _ui;
    double best = Double.MAX_VALUE;
    for (int j = 0; j < _nRep; j++) {
      double[] a = _repA[j], b = _repB[j];
      double cx = a[0] * _rx + a[1] * _ry + a[2] * _rz + b[0];
      double cy = a[3] * _rx + a[4] * _ry + a[5] * _rz + b[1];
      double cz = a[6] * _rx + a[7] * _ry + a[8] * _rz + b[2];
      double dx = _rx - cx, dy = _ry - cy, dz = _rz - cz;
      double t1 = Math.rint(ui[0] * dx + ui[1] * dy + ui[2] * dz);
      double t2 = Math.rint(ui[3] * dx + ui[4] * dy + ui[5] * dz);
      double t3 = Math.rint(ui[6] * dx + ui[7] * dy + ui[8] * dz);
      for (int i1 = -1; i1 <= 1; i1++) {
        for (int i2 = -1; i2 <= 1; i2++) {
          for (int i3 = -1; i3 <= 1; i3++) {
            double a1 = t1 + i1, a2 = t2 + i2, a3 = t3 + i3;
            double ex = cx + u[0] * a1 + u[1] * a2 + u[2] * a3 - _rx;
            double ey = cy + u[3] * a1 + u[4] * a2 + u[5] * a3 - _ry;
            double ez = cz + u[6] * a1 + u[7] * a2 + u[8] * a3 - _rz;
            double d = Math.sqrt(ex * ex + ey * ey + ez * ez);
            if (j == _idRep && d < 1.0e-9 * Math.abs(_m[0])) {
              continue; // the reference itself
            }
            best = Math.min(best, d);
          }
        }
      }
    }
    return best;
  }

  // ---------------------------------------------------------------------------------------------------
  // groups and lattices

  /** the operations of group pNumber (1..230) as {r00, r01, ..., r22, t0, t1, t2} (fractional) */
  public static double[][] operations(int pNumber) {
    String s = OPS[pNumber - 1];
    int n = s.length() / 4;
    double[][] res = new double[n][];
    for (int i = 0; i < n; i++) {
      int[] r = ROTATIONS[s.charAt(4 * i) - '0'];
      double[] o = new double[12];
      for (int k = 0; k < 9; k++) {
        o[k] = r[k];
      }
      for (int k = 0; k < 3; k++) {
        char c = s.charAt(4 * i + 1 + k);
        o[9 + k] = (c <= '9' ? c - '0' : 10 + c - 'A') / 12.0;
      }
      res[i] = o;
    }
    return res;
  }

  /** Hermann-Mauguin symbol of group pNumber */
  public static String symbol(int pNumber) {
    return SYMBOLS[(pNumber < 1 ? 1 : (pNumber > 230 ? 230 : pNumber)) - 1];
  }

  /** 0 triclinic, 1 monoclinic, 2 orthorhombic, 3 tetragonal, 4 trigonal, 5 hexagonal, 6 cubic */
  public static int crystalSystem(int pNumber) {
    if (pNumber <= 2) {
      return 0;
    }
    if (pNumber <= 15) {
      return 1;
    }
    if (pNumber <= 74) {
      return 2;
    }
    if (pNumber <= 142) {
      return 3;
    }
    if (pNumber <= 167) {
      return 4;
    }
    if (pNumber <= 194) {
      return 5;
    }
    return 6;
  }

  /** the conventional cell as the columns of a 3 x 3 matrix (row-major): a along x, b in the x-y plane */
  public static double[] cellVectors(int pNumber, double pA, double pBRatio, double pCRatio, double pAngle) {
    double a = Math.abs(pA);
    if (a < 1.0e-3) {
      a = 1.0e-3;
    }
    double bRatio = clamp(Math.abs(pBRatio), 0.05, 20.0), cRatio = clamp(Math.abs(pCRatio), 0.05, 20.0);
    double b, c, alpha = 90.0, beta = 90.0, gamma = 90.0;
    switch (crystalSystem(pNumber)) {
      case 0:
        b = a * bRatio;
        c = a * cRatio;
        // equal angles: a valid cell for 0 < angle < 120
        alpha = beta = gamma = clamp(pAngle, 30.0, 115.0);
        break;
      case 1:
        b = a * bRatio;
        c = a * cRatio;
        beta = clamp(pAngle, 30.0, 150.0);
        break;
      case 2:
        b = a * bRatio;
        c = a * cRatio;
        break;
      case 3:
        b = a;
        c = a * cRatio;
        break;
      case 4:
      case 5:
        b = a;
        c = a * cRatio;
        gamma = 120.0;
        break;
      default:
        b = a;
        c = a;
        break;
    }
    double ca = Math.cos(Math.toRadians(alpha)), cb = Math.cos(Math.toRadians(beta)), cg = Math.cos(Math.toRadians(gamma)), sg = Math.sin(Math.toRadians(gamma));
    double c1 = c * cb;
    double c2 = c * (ca - cb * cg) / sg;
    double c3 = Math.sqrt(Math.max(1.0e-12, c * c - c1 * c1 - c2 * c2));
    return new double[] { a, b * cg, c1, 0.0, b * sg, c2, 0.0, 0.0, c3 };
  }

  /**
   * A basis (columns, fractional coordinates of the conventional cell) of the lattice generated by the cell
   * and the centring translations (the operations whose rotation is the identity), or null if the centring
   * is none of P, A, B, C, I, F, R.
   */
  public static double[] primitiveFractional(double[][] pOps) {
    double[][] cand = {
        { 1, 0, 0, 0, 1, 0, 0, 0, 1 }, // P
        { 1, 0, 0, 0, 0.5, -0.5, 0, 0.5, 0.5 }, // A: a, (0, 1/2, 1/2), (0, -1/2, 1/2)
        { 0.5, -0.5, 0, 0, 0, 1, 0.5, 0.5, 0 }, // B: (1/2, 0, 1/2), (-1/2, 0, 1/2), b
        { 0.5, -0.5, 0, 0.5, 0.5, 0, 0, 0, 1 }, // C: (1/2, 1/2, 0), (-1/2, 1/2, 0), c
        { -0.5, 0.5, 0.5, 0.5, -0.5, 0.5, 0.5, 0.5, -0.5 }, // I
        { 0, 0.5, 0.5, 0.5, 0, 0.5, 0.5, 0.5, 0 }, // F
        { 2.0 / 3.0, -1.0 / 3.0, -1.0 / 3.0, 1.0 / 3.0, 1.0 / 3.0, -2.0 / 3.0, 1.0 / 3.0, 1.0 / 3.0, 1.0 / 3.0 } // R (obverse)
    };
    int nCentring = 0;
    for (int i = 0; i < pOps.length; i++) {
      if (isIdentityRotation(pOps[i])) {
        nCentring++;
      }
    }
    for (int c = 0; c < cand.length; c++) {
      double[] bm = cand[c];
      double det = Math.abs(det(bm));
      // the basis must span exactly the centring: volume 1 / (number of centring translations) ...
      if (Math.abs(det * nCentring - 1.0) > 1.0e-9) {
        continue;
      }
      // ... and contain every centring translation
      double[] bi = new double[9];
      invert(bm, bi);
      boolean ok = true;
      for (int i = 0; i < pOps.length && ok; i++) {
        if (!isIdentityRotation(pOps[i])) {
          continue;
        }
        double[] o = pOps[i];
        for (int r = 0; r < 3 && ok; r++) {
          double v = bi[3 * r] * o[9] + bi[3 * r + 1] * o[10] + bi[3 * r + 2] * o[11];
          if (Math.abs(v - Math.rint(v)) > 1.0e-9) {
            ok = false;
          }
        }
      }
      if (ok) {
        return bm;
      }
    }
    return null;
  }

  private static boolean isIdentityRotation(double[] o) {
    return o[0] == 1 && o[1] == 0 && o[2] == 0 && o[3] == 0 && o[4] == 1 && o[5] == 0 && o[6] == 0 && o[7] == 0 && o[8] == 1;
  }

  private static boolean sameRotation(double[] o1, double[] o2) {
    for (int k = 0; k < 9; k++) {
      if (o1[k] != o2[k]) {
        return false;
      }
    }
    return true;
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
      bs[i] = new double[] { b[i][0], b[i][1], b[i][2] };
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

  private static double clamp(double v, double lo, double hi) {
    return v < lo ? lo : (v > hi ? hi : v);
  }

  private static double[] mul(double[] a, double[] b) {
    double[] r = new double[9];
    for (int i = 0; i < 3; i++) {
      for (int j = 0; j < 3; j++) {
        r[3 * i + j] = a[3 * i] * b[j] + a[3 * i + 1] * b[3 + j] + a[3 * i + 2] * b[6 + j];
      }
    }
    return r;
  }

  private static double det(double[] a) {
    return a[0] * (a[4] * a[8] - a[5] * a[7]) - a[1] * (a[3] * a[8] - a[5] * a[6]) + a[2] * (a[3] * a[7] - a[4] * a[6]);
  }

  private static void invert(double[] a, double[] r) {
    double d = det(a);
    r[0] = (a[4] * a[8] - a[5] * a[7]) / d;
    r[1] = (a[2] * a[7] - a[1] * a[8]) / d;
    r[2] = (a[1] * a[5] - a[2] * a[4]) / d;
    r[3] = (a[5] * a[6] - a[3] * a[8]) / d;
    r[4] = (a[0] * a[8] - a[2] * a[6]) / d;
    r[5] = (a[2] * a[3] - a[0] * a[5]) / d;
    r[6] = (a[3] * a[7] - a[4] * a[6]) / d;
    r[7] = (a[1] * a[6] - a[0] * a[7]) / d;
    r[8] = (a[0] * a[4] - a[1] * a[3]) / d;
  }

  // ---------------------------------------------------------------------------------------------------
  // accessors for tests

  public double[] getReference() {
    return new double[] { _rx, _ry, _rz };
  }

  public double[] getCell() {
    return copyOf(_m);
  }

  public double[] getReducedBasis() {
    return copyOf(_u);
  }

  private static double[] copyOf(double[] a) {
    double[] r = new double[a.length];
    System.arraycopy(a, 0, r, 0, a.length);
    return r;
  }

  public int getRepresentativeCount() {
    return _nRep;
  }

  public double[][] getRepresentativeMaps() {
    double[][] r = new double[_nRep][];
    for (int j = 0; j < _nRep; j++) {
      r[j] = new double[] { _repA[j][0], _repA[j][1], _repA[j][2], _repA[j][3], _repA[j][4], _repA[j][5], _repA[j][6], _repA[j][7], _repA[j][8], _repB[j][0], _repB[j][1], _repB[j][2] };
    }
    return r;
  }

  public double[] getNearestPoint() {
    return new double[] { _q[0], _q[1], _q[2], _nearRep, _nearD2 };
  }

  // ---------------------------------------------------------------------------------------------------
  // parameters

  @Override
  public String getName() {
    return "space_group";
  }

  @Override
  public String[] getParameterNames() {
    return paramNames;
  }

  @Override
  public Object[] getParameterValues() {
    return new Object[] { group, mode, cell_a, b_ratio, c_ratio, angle, cells_a, cells_b, cells_c, ref_a, ref_b, ref_c, gap, rot_x, rot_y, rot_z, scale, off_x, off_y, off_z,
        direct_color, dc_blend };
  }

  @Override
  public void setParameter(String pName, double pValue) {
    _ready = false;
    if (PARAM_GROUP.equalsIgnoreCase(pName)) {
      group = limitIntVal((int) Math.round(pValue), 1, 230);
    }
    else if (PARAM_MODE.equalsIgnoreCase(pName)) {
      mode = limitIntVal((int) Math.round(pValue), 0, 3);
    }
    else if (PARAM_CELL_A.equalsIgnoreCase(pName)) {
      cell_a = pValue;
    }
    else if (PARAM_B_RATIO.equalsIgnoreCase(pName)) {
      b_ratio = pValue;
    }
    else if (PARAM_C_RATIO.equalsIgnoreCase(pName)) {
      c_ratio = pValue;
    }
    else if (PARAM_ANGLE.equalsIgnoreCase(pName)) {
      angle = pValue;
    }
    else if (PARAM_CELLS_A.equalsIgnoreCase(pName)) {
      cells_a = limitIntVal((int) Math.round(pValue), 1, 64);
    }
    else if (PARAM_CELLS_B.equalsIgnoreCase(pName)) {
      cells_b = limitIntVal((int) Math.round(pValue), 1, 64);
    }
    else if (PARAM_CELLS_C.equalsIgnoreCase(pName)) {
      cells_c = limitIntVal((int) Math.round(pValue), 1, 64);
    }
    else if (PARAM_REF_A.equalsIgnoreCase(pName)) {
      ref_a = pValue;
    }
    else if (PARAM_REF_B.equalsIgnoreCase(pName)) {
      ref_b = pValue;
    }
    else if (PARAM_REF_C.equalsIgnoreCase(pName)) {
      ref_c = pValue;
    }
    else if (PARAM_GAP.equalsIgnoreCase(pName)) {
      gap = pValue;
    }
    else if (PARAM_ROT_X.equalsIgnoreCase(pName)) {
      rot_x = pValue;
    }
    else if (PARAM_ROT_Y.equalsIgnoreCase(pName)) {
      rot_y = pValue;
    }
    else if (PARAM_ROT_Z.equalsIgnoreCase(pName)) {
      rot_z = pValue;
    }
    else if (PARAM_SCALE.equalsIgnoreCase(pName)) {
      scale = pValue;
    }
    else if (PARAM_OFF_X.equalsIgnoreCase(pName)) {
      off_x = pValue;
    }
    else if (PARAM_OFF_Y.equalsIgnoreCase(pName)) {
      off_y = pValue;
    }
    else if (PARAM_OFF_Z.equalsIgnoreCase(pName)) {
      off_z = pValue;
    }
    else if (PARAM_DIRECT_COLOR.equalsIgnoreCase(pName)) {
      direct_color = limitIntVal((int) Math.round(pValue), 0, 3);
    }
    else if (PARAM_DC_BLEND.equalsIgnoreCase(pName)) {
      dc_blend = limitVal(pValue, 0.0, 1.0);
    }
    else {
      throw new IllegalArgumentException(pName);
    }
  }

  @Override
  public void randomize() {
  	group = (int) (Math.random() * 230 + 1);
  	cell_a = Math.random() * 2.0;
  	b_ratio = Math.random() * 2.0;
  	c_ratio = Math.random() * 2.0;
  	angle = Math.random() * 120.0 + 30.0;
  	if (Math.random() < 0.6) {
  		cells_a = (int) (Math.random() * 5 + 3);
  		cells_b = (int) (Math.random() * 5 + 3);
  		cells_c = (int) (Math.random() * 5 + 3);
  	} else {
  		cells_a = (int) (Math.random() * 64 + 1);
  		cells_b = (int) (Math.random() * 64 + 1);
  		cells_c = (int) (Math.random() * 64 + 1);
  	}
  	ref_a = Math.random() * 4.0 - 2.0;
  	ref_b = Math.random() * 4.0 - 2.0;
  	ref_c = Math.random() * 4.0 - 2.0;
  	gap = Math.random();
  	rot_x = Math.random() * 360.0 - 180.0;
  	rot_y = Math.random() * 360.0 - 180.0;
  	rot_z = Math.random() * 360.0 - 180.0;
  	scale = Math.random() * 1.5 + 0.5;
  	off_x = Math.random() * 4.0 - 2.0;
  	off_y = Math.random() * 4.0 - 2.0;
  	off_z = Math.random() * 4.0 - 2.0;
  	direct_color = (int) (Math.random() * 4);
  	dc_blend = Math.random();
  }

  @Override
  public VariationFuncType[] getVariationTypes() {
    return new VariationFuncType[] { VariationFuncType.VARTYPE_3D, VariationFuncType.VARTYPE_DC };
  }

  // ---------------------------------------------------------------------------------------------------
  // the group tables (generated from spglib 2.x, spglib.get_symmetry_from_database for the first Hall number
  // of each group; the same tables as the space-group post symmetry)

  /** the rotation parts that occur, row-major 3 x 3, in conventional fractional coordinates */
  private static final int[][] ROTATIONS = {
      { 1, 0, 0, 0, 1, 0, 0, 0, 1 },
      { -1, 0, 0, 0, -1, 0, 0, 0, -1 },
      { -1, 0, 0, 0, 1, 0, 0, 0, -1 },
      { 1, 0, 0, 0, -1, 0, 0, 0, 1 },
      { -1, 0, 0, 0, -1, 0, 0, 0, 1 },
      { 1, 0, 0, 0, -1, 0, 0, 0, -1 },
      { -1, 0, 0, 0, 1, 0, 0, 0, 1 },
      { 1, 0, 0, 0, 1, 0, 0, 0, -1 },
      { 0, -1, 0, 1, 0, 0, 0, 0, 1 },
      { 0, 1, 0, -1, 0, 0, 0, 0, 1 },
      { 0, 1, 0, -1, 0, 0, 0, 0, -1 },
      { 0, -1, 0, 1, 0, 0, 0, 0, -1 },
      { 0, -1, 0, -1, 0, 0, 0, 0, -1 },
      { 0, 1, 0, 1, 0, 0, 0, 0, -1 },
      { 0, 1, 0, 1, 0, 0, 0, 0, 1 },
      { 0, -1, 0, -1, 0, 0, 0, 0, 1 },
      { 0, -1, 0, 1, -1, 0, 0, 0, 1 },
      { -1, 1, 0, -1, 0, 0, 0, 0, 1 },
      { 0, 1, 0, -1, 1, 0, 0, 0, -1 },
      { 1, -1, 0, 1, 0, 0, 0, 0, -1 },
      { -1, 1, 0, 0, 1, 0, 0, 0, -1 },
      { 1, 0, 0, 1, -1, 0, 0, 0, -1 },
      { 1, -1, 0, 0, -1, 0, 0, 0, -1 },
      { -1, 0, 0, -1, 1, 0, 0, 0, -1 },
      { -1, 1, 0, 0, 1, 0, 0, 0, 1 },
      { 1, 0, 0, 1, -1, 0, 0, 0, 1 },
      { 1, -1, 0, 0, -1, 0, 0, 0, 1 },
      { -1, 0, 0, -1, 1, 0, 0, 0, 1 },
      { 1, -1, 0, 1, 0, 0, 0, 0, 1 },
      { 0, 1, 0, -1, 1, 0, 0, 0, 1 },
      { -1, 1, 0, -1, 0, 0, 0, 0, -1 },
      { 0, -1, 0, 1, -1, 0, 0, 0, -1 },
      { 0, 0, 1, 1, 0, 0, 0, 1, 0 },
      { 0, 0, 1, -1, 0, 0, 0, -1, 0 },
      { 0, 0, -1, 1, 0, 0, 0, -1, 0 },
      { 0, 0, -1, -1, 0, 0, 0, 1, 0 },
      { 0, 1, 0, 0, 0, 1, 1, 0, 0 },
      { 0, -1, 0, 0, 0, 1, -1, 0, 0 },
      { 0, -1, 0, 0, 0, -1, 1, 0, 0 },
      { 0, 1, 0, 0, 0, -1, -1, 0, 0 },
      { 0, 0, -1, -1, 0, 0, 0, -1, 0 },
      { 0, 0, -1, 1, 0, 0, 0, 1, 0 },
      { 0, 0, 1, -1, 0, 0, 0, 1, 0 },
      { 0, 0, 1, 1, 0, 0, 0, -1, 0 },
      { 0, -1, 0, 0, 0, -1, -1, 0, 0 },
      { 0, 1, 0, 0, 0, -1, 1, 0, 0 },
      { 0, 1, 0, 0, 0, 1, -1, 0, 0 },
      { 0, -1, 0, 0, 0, 1, 1, 0, 0 },
      { 0, 0, 1, 0, -1, 0, 1, 0, 0 },
      { 0, 0, 1, 0, 1, 0, -1, 0, 0 },
      { 0, 0, -1, 0, -1, 0, -1, 0, 0 },
      { 0, 0, -1, 0, 1, 0, 1, 0, 0 },
      { 1, 0, 0, 0, 0, 1, 0, -1, 0 },
      { -1, 0, 0, 0, 0, 1, 0, 1, 0 },
      { -1, 0, 0, 0, 0, -1, 0, -1, 0 },
      { 1, 0, 0, 0, 0, -1, 0, 1, 0 },
      { 0, 0, -1, 0, 1, 0, -1, 0, 0 },
      { 0, 0, -1, 0, -1, 0, 1, 0, 0 },
      { 0, 0, 1, 0, 1, 0, 1, 0, 0 },
      { 0, 0, 1, 0, -1, 0, -1, 0, 0 },
      { -1, 0, 0, 0, 0, -1, 0, 1, 0 },
      { 1, 0, 0, 0, 0, -1, 0, -1, 0 },
      { 1, 0, 0, 0, 0, 1, 0, 1, 0 },
      { -1, 0, 0, 0, 0, 1, 0, -1, 0 },
  };

  /** short Hermann-Mauguin symbols, index = number - 1 */
  private static final String[] SYMBOLS = {
      "P1", "P-1", "P2", "P2_1", "C2", "Pm", "Pc", "Cm",
      "Cc", "P2/m", "P2_1/m", "C2/m", "P2/c", "P2_1/c", "C2/c", "P222",
      "P222_1", "P2_12_12", "P2_12_12_1", "C222_1", "C222", "F222", "I222", "I2_12_12_1",
      "Pmm2", "Pmc2_1", "Pcc2", "Pma2", "Pca2_1", "Pnc2", "Pmn2_1", "Pba2",
      "Pna2_1", "Pnn2", "Cmm2", "Cmc2_1", "Ccc2", "Amm2", "Aem2", "Ama2",
      "Aea2", "Fmm2", "Fdd2", "Imm2", "Iba2", "Ima2", "Pmmm", "Pnnn",
      "Pccm", "Pban", "Pmma", "Pnna", "Pmna", "Pcca", "Pbam", "Pccn",
      "Pbcm", "Pnnm", "Pmmn", "Pbcn", "Pbca", "Pnma", "Cmcm", "Cmce",
      "Cmmm", "Cccm", "Cmme", "Ccce", "Fmmm", "Fddd", "Immm", "Ibam",
      "Ibca", "Imma", "P4", "P4_1", "P4_2", "P4_3", "I4", "I4_1",
      "P-4", "I-4", "P4/m", "P4_2/m", "P4/n", "P4_2/n", "I4/m", "I4_1/a",
      "P422", "P42_12", "P4_122", "P4_12_12", "P4_222", "P4_22_12", "P4_322", "P4_32_12",
      "I422", "I4_122", "P4mm", "P4bm", "P4_2cm", "P4_2nm", "P4cc", "P4nc",
      "P4_2mc", "P4_2bc", "I4mm", "I4cm", "I4_1md", "I4_1cd", "P-42m", "P-42c",
      "P-42_1m", "P-42_1c", "P-4m2", "P-4c2", "P-4b2", "P-4n2", "I-4m2", "I-4c2",
      "I-42m", "I-42d", "P4/mmm", "P4/mcc", "P4/nbm", "P4/nnc", "P4/mbm", "P4/mnc",
      "P4/nmm", "P4/ncc", "P4_2/mmc", "P4_2/mcm", "P4_2/nbc", "P4_2/nnm", "P4_2/mbc", "P4_2/mnm",
      "P4_2/nmc", "P4_2/ncm", "I4/mmm", "I4/mcm", "I4_1/amd", "I4_1/acd", "P3", "P3_1",
      "P3_2", "R3", "P-3", "R-3", "P312", "P321", "P3_112", "P3_121",
      "P3_212", "P3_221", "R32", "P3m1", "P31m", "P3c1", "P31c", "R3m",
      "R3c", "P-31m", "P-31c", "P-3m1", "P-3c1", "R-3m", "R-3c", "P6",
      "P6_1", "P6_5", "P6_2", "P6_4", "P6_3", "P-6", "P6/m", "P6_3/m",
      "P622", "P6_122", "P6_522", "P6_222", "P6_422", "P6_322", "P6mm", "P6cc",
      "P6_3cm", "P6_3mc", "P-6m2", "P-6c2", "P-62m", "P-62c", "P6/mmm", "P6/mcc",
      "P6_3/mcm", "P6_3/mmc", "P23", "F23", "I23", "P2_13", "I2_13", "Pm-3",
      "Pn-3", "Fm-3", "Fd-3", "Im-3", "Pa-3", "Ia-3", "P432", "P4_232",
      "F432", "F4_132", "I432", "P4_332", "P4_132", "I4_132", "P-43m", "F-43m",
      "I-43m", "P-43n", "F-43c", "I-43d", "Pm-3m", "Pn-3n", "Pm-3n", "Pn-3m",
      "Fm-3m", "Fm-3c", "Fd-3m", "Fd-3c", "Im-3m", "Ia-3d",
  };

  /** the operations of each group, 4 characters each (see the class comment), index = number - 1 */
  private static final String[] OPS = {
      "0000", // 1 P1, 1 operations
      "00001000", // 2 P-1, 2 operations
      "00002000", // 3 P2, 2 operations
      "00002060", // 4 P2_1, 2 operations
      "0000200006602660", // 5 C2, 4 operations
      "00003000", // 6 Pm, 2 operations
      "00003006", // 7 Pc, 2 operations
      "0000300006603660", // 8 Cm, 4 operations
      "0000300606603666", // 9 Cc, 4 operations
      "0000100020003000", // 10 P2/m, 4 operations
      "0000100020603060", // 11 P2_1/m, 4 operations
      "00001000200030000660166026603660", // 12 C2/m, 8 operations
      "0000100020063006", // 13 P2/c, 4 operations
      "0000100020663066", // 14 P2_1/c, 4 operations
      "00001000200630060660166026663666", // 15 C2/c, 8 operations
      "0000400050002000", // 16 P222, 4 operations
      "0000400650002006", // 17 P222_1, 4 operations
      "0000400056602660", // 18 P2_12_12, 4 operations
      "0000460656602066", // 19 P2_12_12_1, 4 operations
      "00004006500020060660466656602666", // 20 C222_1, 8 operations
      "00004000500020000660466056602660", // 21 C222, 8 operations
      "0000400050002000006640665066206606064606560626060660466056602660", // 22 F222, 16 operations
      "00004000500020000666466656662666", // 23 I222, 8 operations
      "00004060500620660666460656602600", // 24 I2_12_12_1, 8 operations
      "0000400060003000", // 25 Pmm2, 4 operations
      "0000400660003006", // 26 Pmc2_1, 4 operations
      "0000400060063006", // 27 Pcc2, 4 operations
      "0000400066003600", // 28 Pma2, 4 operations
      "0000400666063600", // 29 Pca2_1, 4 operations
      "0000400060663066", // 30 Pnc2, 4 operations
      "0000460660003606", // 31 Pmn2_1, 4 operations
      "0000400066603660", // 32 Pba2, 4 operations
      "0000400666663660", // 33 Pna2_1, 4 operations
      "0000400066663666", // 34 Pnn2, 4 operations
      "00004000600030000660466066603660", // 35 Cmm2, 8 operations
      "00004006600030060660466666603666", // 36 Cmc2_1, 8 operations
      "00004000600630060660466066663666", // 37 Ccc2, 8 operations
      "00004000600030000066406660663066", // 38 Amm2, 8 operations
      "00004000606030600066406660063006", // 39 Aem2, 8 operations
      "00004000660036000066406666663666", // 40 Ama2, 8 operations
      "00004000666036600066406666063606", // 41 Aea2, 8 operations
      "0000400060003000006640666066306606064606660636060660466066603660", // 42 Fmm2, 16 operations
      "0000400063993399006640666333333306064606699339930660466069393939", // 43 Fdd2, 16 operations
      "00004000600030000666466666663666", // 44 Imm2, 8 operations
      "00004000600630060666466666603660", // 45 Iba2, 8 operations
      "00004000660036000666466660663066", // 46 Ima2, 8 operations
      "00001000400070005000600020003000", // 47 Pmmm, 8 operations
      "00004000500020001666766666663666", // 48 Pnnn, 8 operations
      "00001000400070005006600620063006", // 49 Pccm, 8 operations
      "00004000500020001660766066603660", // 50 Pban, 8 operations
      "00001000460076005600660020003000", // 51 Pmma, 8 operations
      "00001000460076005066606626663666", // 52 Pnna, 8 operations
      "00001000460676065000600026063606", // 53 Pmna, 8 operations
      "00001000460076005606660620063006", // 54 Pcca, 8 operations
      "00001000400070005660666026603660", // 55 Pbam, 8 operations
      "00001000466076605606660620663066", // 56 Pccn, 8 operations
      "00001000400670065060606020663066", // 57 Pbcm, 8 operations
      "00001000400070005666666626663666", // 58 Pnnm, 8 operations
      "00004000566026601660766060003000", // 59 Pmmn, 8 operations
      "00001000466676665660666020063006", // 60 Pbcn, 8 operations
      "00001000460676065660666020663066", // 61 Pbca, 8 operations
      "00001000460676065666666620603060", // 62 Pnma, 8 operations
      "0000100040067006500060002006300606601660466676665660666026663666", // 63 Cmcm, 16 operations
      "0000100046067606500060002606360606601660406670665660666020663066", // 64 Cmce, 16 operations
      "0000100040007000500060002000300006601660466076605660666026603660", // 65 Cmmm, 16 operations
      "0000100040007000500660062006300606601660466076605666666626663666", // 66 Cccm, 16 operations
      "0000100046007600500060002600360006601660406070605660666020603060", // 67 Cmme, 16 operations
      "0000400050002000160676066606360606604660566026601066706660663066", // 68 Ccce, 16 operations
      "00001000400070005000600020003000006610664066706650666066206630660606160646067606560666062606360606601660466076605660666026603660", // 69 Fmmm, 32 operations
      "00004000500020001333733363333333006640665066206613997399639933990606460656062606193979396939393906604660566026601993799369933993", // 70 Fddd, 32 operations
      "0000100040007000500060002000300006661666466676665666666626663666", // 71 Immm, 16 operations
      "0000100040007000500660062006300606661666466676665660666026603660", // 72 Ibam, 16 operations
      "0000100040607060500660062066306606661666460676065660666026003600", // 73 Ibca, 16 operations
      "0000100040607060500060002060306006661666460676065666666626063606", // 74 Imma, 16 operations
      "0000800040009000", // 75 P4, 4 operations
      "0000800340069009", // 76 P4_1, 4 operations
      "0000800640009006", // 77 P4_2, 4 operations
      "0000800940069003", // 78 P4_3, 4 operations
      "00008000400090000666866646669666", // 79 I4, 8 operations
      "00008063466696090666860940009063", // 80 I4_1, 8 operations
      "0000:0004000;000", // 81 P-4, 4 operations
      "0000:0004000;0000666:6664666;666", // 82 I-4, 8 operations
      "000010008000:000400070009000;000", // 83 P4/m, 8 operations
      "000010008006:006400070009006;006", // 84 P4_2/m, 8 operations
      "00008660400096601660:0007660;000", // 85 P4/n, 8 operations
      "00008666400096661666:0007666;000", // 86 P4_2/n, 8 operations
      "000010008000:000400070009000;000066616668666:666466676669666;666", // 87 I4/m, 16 operations
      "00008063466696091063:0007609;66606668609400090631609:6667063;000", // 88 I4_1/a, 16 operations
      "00008000400090005000<0002000=000", // 89 P422, 8 operations
      "00008660400096605660<0002660=000", // 90 P42_12, 8 operations
      "00008003400690095006<0032000=009", // 91 P4_122, 8 operations
      "00008663400696695669<0062663=000", // 92 P4_12_12, 8 operations
      "00008006400090065000<0062000=006", // 93 P4_222, 8 operations
      "00008666400096665666<0002666=000", // 94 P4_22_12, 8 operations
      "00008009400690035006<0092000=003", // 95 P4_322, 8 operations
      "00008669400696635663<0062669=000", // 96 P4_32_12, 8 operations
      "00008000400090005000<0002000=00006668666466696665666<6662666=666", // 97 I422, 16 operations
      "00008063466696095063<0002609=66606668609400090635609<6662063=000", // 98 I4_122, 16 operations
      "00008000400090006000>0003000?000", // 99 P4mm, 8 operations
      "00008000400090006660>6603660?660", // 100 P4bm, 8 operations
      "00008006400090066006>0003006?000", // 101 P4_2cm, 8 operations
      "00008666400096666666>0003666?000", // 102 P4_2nm, 8 operations
      "00008000400090006006>0063006?006", // 103 P4cc, 8 operations
      "00008000400090006666>6663666?666", // 104 P4nc, 8 operations
      "00008006400090066000>0063000?006", // 105 P4_2mc, 8 operations
      "00008006400090066660>6663660?666", // 106 P4_2bc, 8 operations
      "00008000400090006000>0003000?00006668666466696666666>6663666?666", // 107 I4mm, 16 operations
      "00008000400090006006>0063006?00606668666466696666660>6603660?660", // 108 I4cm, 16 operations
      "00008063466696096000>0633666?60906668609400090636666>6093000?063", // 109 I4_1md, 16 operations
      "00008063466696096006>0693660?60306668609400090636660>6033006?069", // 110 I4_1cd, 16 operations
      "0000:0004000;0005000>0002000?000", // 111 P-42m, 8 operations
      "0000:0004000;0005006>0062006?006", // 112 P-42c, 8 operations
      "0000:0004000;0005660>6602660?660", // 113 P-42_1m, 8 operations
      "0000:0004000;0005666>6662666?666", // 114 P-42_1c, 8 operations
      "0000:0004000;0006000<0003000=000", // 115 P-4m2, 8 operations
      "0000:0004000;0006006<0063006=006", // 116 P-4c2, 8 operations
      "0000:0004000;0006660<6603660=660", // 117 P-4b2, 8 operations
      "0000:0004000;0006666<6663666=666", // 118 P-4n2, 8 operations
      "0000:0004000;0006000<0003000=0000666:6664666;6666666<6663666=666", // 119 I-4m2, 16 operations
      "0000:0004000;0006006<0063006=0060666:6664666;6666660<6603660=660", // 120 I-4c2, 16 operations
      "0000:0004000;0005000>0002000?0000666:6664666;6665666>6662666?666", // 121 I-42m, 16 operations
      "0000:0004000;0005063>0632063?0630666:6664666;6665609>6092609?609", // 122 I-42d, 16 operations
      "000010008000:000400070009000;00050006000<000>00020003000=000?000", // 123 P4/mmm, 16 operations
      "000010008000:000400070009000;00050066006<006>00620063006=006?006", // 124 P4/mcc, 16 operations
      "00008000400090005000<0002000=0001660:6607660;6606660>6603660?660", // 125 P4/nbm, 16 operations
      "00008000400090005000<0002000=0001666:6667666;6666666>6663666?666", // 126 P4/nnc, 16 operations
      "000010008000:000400070009000;00056606660<660>66026603660=660?660", // 127 P4/mbm, 16 operations
      "000010008000:000400070009000;00056666666<666>66626663666=666?666", // 128 P4/mnc, 16 operations
      "00008660400096605660<0002660=0001660:0007660;0006000>6603000?660", // 129 P4/nmm, 16 operations
      "00008660400096605666<0062666=0061660:0007660;0006006>6663006?666", // 130 P4/ncc, 16 operations
      "000010008006:006400070009006;00650006000<006>00620003000=006?006", // 131 P4_2/mmc, 16 operations
      "000010008006:006400070009006;00650066006<000>00020063006=000?000", // 132 P4_2/mcm, 16 operations
      "00008666400096665006<6602006=6601666:0007666;0006660>0063660?006", // 133 P4_2/nbc, 16 operations
      "00008666400096665000<6662000=6661666:0007666;0006666>0003666?000", // 134 P4_2/nnm, 16 operations
      "000010008006:006400070009006;00656606660<666>66626603660=666?666", // 135 P4_2/mbc, 16 operations
      "000010008666:666400070009666;66656666666<000>00026663666=000?000", // 136 P4_2/mnm, 16 operations
      "00008666400096665666<0002666=0001666:0007666;0006000>6663000?666", // 137 P4_2/nmc, 16 operations
      "00008666400096665660<0062660=0061666:0007666;0006006>6603006?660", // 138 P4_2/ncm, 16 operations
      "000010008000:000400070009000;00050006000<000>00020003000=000?000066616668666:666466676669666;66656666666<666>66626663666=666?666", // 139 I4/mmm, 32 operations
      "000010008000:000400070009000;00050066006<006>00620063006=006?006066616668666:666466676669666;66656606660<660>66026603660=660?660", // 140 I4/mcm, 32 operations
      "00008063466696095063<0002609=6661063:0007609;6666000>0633666?60906668609400090635609<6662063=0001609:6667063;0006666>6093000?063", // 141 I4_1/amd, 32 operations
      "00008063466696095603<6602069=0061063:0007609;6666660>6033006?06906668609400090635069<0062603=6601609:6667063;0006006>0693660?603", // 142 I4_1/acd, 32 operations
      "0000@000A000", // 143 P3, 3 operations
      "0000@004A008", // 144 P3_1, 3 operations
      "0000@008A004", // 145 P3_2, 3 operations
      "0000@000A0000844@844A8440488@488A488", // 146 R3, 9 operations
      "00001000@000B000A000C000", // 147 P-3, 6 operations
      "00001000@000B000A000C00008441844@844B844A844C84404881488@488B488A488C488", // 148 R-3, 18 operations
      "0000@000A000<000D000E000", // 149 P312, 6 operations
      "0000@000A000=000F000G000", // 150 P321, 6 operations
      "0000@004A008<008D004E000", // 151 P3_112, 6 operations
      "0000@004A008=000F008G004", // 152 P3_121, 6 operations
      "0000@008A004<004D008E000", // 153 P3_212, 6 operations
      "0000@008A004=000F004G008", // 154 P3_221, 6 operations
      "0000@000A000=000F000G0000844@844A844=844F844G8440488@488A488=488F488G488", // 155 R32, 18 operations
      "0000@000A000?000H000I000", // 156 P3m1, 6 operations
      "0000@000A000>000J000K000", // 157 P31m, 6 operations
      "0000@000A000?006H006I006", // 158 P3c1, 6 operations
      "0000@000A000>006J006K006", // 159 P31c, 6 operations
      "0000@000A000?000H000I0000844@844A844?844H844I8440488@488A488?488H488I488", // 160 R3m, 18 operations
      "0000@000A000?006H006I0060844@844A844?84AH84AI84A0488@488A488?482H482I482", // 161 R3c, 18 operations
      "00001000@000B000A000C000<000>000D000J000E000K000", // 162 P-31m, 12 operations
      "00001000@000B000A000C000<006>006D006J006E006K006", // 163 P-31c, 12 operations
      "00001000@000B000A000C000=000?000F000H000G000I000", // 164 P-3m1, 12 operations
      "00001000@000B000A000C000=006?006F006H006G006I006", // 165 P-3c1, 12 operations
      "00001000@000B000A000C000=000?000F000H000G000I00008441844@844B844A844C844=844?844F844H844G844I84404881488@488B488A488C488=488?488F488H488G488I488", // 166 R-3m, 36 operations
      "00001000@000B000A000C000=006?006F006H006G006I00608441844@844B844A844C844=84A?84AF84AH84AG84AI84A04881488@488B488A488C488=482?482F482H482G482I482", // 167 R-3c, 36 operations
      "0000L000@0004000A000M000", // 168 P6, 6 operations
      "0000L002@0044006A008M00A", // 169 P6_1, 6 operations
      "0000L00A@0084006A004M002", // 170 P6_5, 6 operations
      "0000L004@0084000A004M008", // 171 P6_2, 6 operations
      "0000L008@0044000A008M004", // 172 P6_4, 6 operations
      "0000L006@0004006A000M006", // 173 P6_3, 6 operations
      "0000N000@0007000A000O000", // 174 P-6, 6 operations
      "00001000L000N000@000B00040007000A000C000M000O000", // 175 P6/m, 12 operations
      "00001000L006N006@000B00040067006A000C000M006O006", // 176 P6_3/m, 12 operations
      "0000L000@0004000A000M000<000G000D000=000E000F000", // 177 P622, 12 operations
      "0000L002@0044006A008M00A<00AG008D006=004E002F000", // 178 P6_122, 12 operations
      "0000L00A@0084006A004M002<002G004D006=008E00AF000", // 179 P6_522, 12 operations
      "0000L004@0084000A004M008<008G004D000=008E004F000", // 180 P6_222, 12 operations
      "0000L008@0044000A008M004<004G008D000=004E008F000", // 181 P6_422, 12 operations
      "0000L006@0004006A000M006<006G000D006=000E006F000", // 182 P6_322, 12 operations
      "0000L000@0004000A000M000>000I000J000?000K000H000", // 183 P6mm, 12 operations
      "0000L000@0004000A000M000>006I006J006?006K006H006", // 184 P6cc, 12 operations
      "0000L006@0004006A000M006>000I006J000?006K000H006", // 185 P6_3cm, 12 operations
      "0000L006@0004006A000M006>006I000J006?000K006H000", // 186 P6_3mc, 12 operations
      "0000N000@0007000A000O000<000I000D000?000E000H000", // 187 P-6m2, 12 operations
      "0000N006@0007006A000O006<000I006D000?006E000H006", // 188 P-6c2, 12 operations
      "0000N000@0007000A000O000>000G000J000=000K000F000", // 189 P-62m, 12 operations
      "0000N006@0007006A000O006>006G000J006=000K006F000", // 190 P-62c, 12 operations
      "00001000L000N000@000B00040007000A000C000M000O000<000>000G000I000D000J000=000?000E000K000F000H000", // 191 P6/mmm, 24 operations
      "00001000L000N000@000B00040007000A000C000M000O000<006>006G006I006D006J006=006?006E006K006F006H006", // 192 P6/mcc, 24 operations
      "00001000L006N006@000B00040067006A000C000M006O006<000>000G006I006D000J000=006?006E000K000F006H006", // 193 P6_3/mcm, 24 operations
      "00001000L006N006@000B00040067006A000C000M006O006<006>006G000I000D006J006=000?000E006K006F000H000", // 194 P6_3/mmc, 24 operations
      "0000400050002000P000Q000R000S000T000U000V000W000", // 195 P23, 12 operations
      "0000400050002000P000Q000R000S000T000U000V000W0000066406650662066P066Q066R066S066T066U066V066W0660606460656062606P606Q606R606S606T606U606V606W6060660466056602660P660Q660R660S660T660U660V660W660", // 196 F23, 48 operations
      "0000400050002000P000Q000R000S000T000U000V000W0000666466656662666P666Q666R666S666T666U666V666W666", // 197 I23, 24 operations
      "0000460656602066P000Q660R066S606T000U066V606W660", // 198 P2_13, 12 operations
      "0000406050062066P000Q006R600S606T000U600V060W6600666460656602600P666Q660R066S060T666U066V606W006", // 199 I2_13, 24 operations
      "00001000400070005000600020003000P000X000Q000Y000R000Z000S000[000T000\\000U000]000V000^000W000_000", // 200 Pm-3, 24 operations
      "0000400050002000P000Q000R000S000T000U000V000W0001666766666663666X666Y666Z666[666\\666]666^666_666", // 201 Pn-3, 24 operations
      "00001000400070005000600020003000P000X000Q000Y000R000Z000S000[000T000\\000U000]000V000^000W000_00000661066406670665066606620663066P066X066Q066Y066R066Z066S066[066T066\\066U066]066V066^066W066_06606061606460676065606660626063606P606X606Q606Y606R606Z606S606[606T606\\606U606]606V606^606W606_60606601660466076605660666026603660P660X660Q660Y660R660Z660S660[660T660\\660U660]660V660^660W660_660", // 202 Fm-3, 96 operations
      "0000400050002000P000Q000R000S000T000U000V000W0001333733363333333X333Y333Z333[333\\333]333^333_3330066406650662066P066Q066R066S066T066U066V066W0661399739963993399X399Y399Z399[399\\399]399^399_3990606460656062606P606Q606R606S606T606U606V606W6061939793969393939X939Y939Z939[939\\939]939^939_9390660466056602660P660Q660R660S660T660U660V660W6601993799369933993X993Y993Z993[993\\993]993^993_993", // 203 Fd-3, 96 operations
      "00001000400070005000600020003000P000X000Q000Y000R000Z000S000[000T000\\000U000]000V000^000W000_00006661666466676665666666626663666P666X666Q666Y666R666Z666S666[666T666\\666U666]666V666^666W666_666", // 204 Im-3, 48 operations
      "00001000460676065660666020663066P000X000Q660Y660R066Z066S606[606T000\\000U066]066V606^606W660_660", // 205 Pa-3, 24 operations
      "00001000406070605006600620663066P000X000Q006Y006R600Z600S606[606T000\\000U600]600V060^060W660_66006661666460676065660666026003600P666X666Q660Y660R066Z066S060[060T666\\666U066]066V606^606W006_006", // 206 Ia-3, 48 operations
      "00008000400090005000<0002000=000P000`000Q000a000R000b000S000c000T000d000U000e000V000f000W000g000", // 207 P432, 24 operations
      "00008666400096665000<6662000=666P000`666Q000a666R000b666S000c666T000d666U000e666V000f666W000g666", // 208 P4_232, 24 operations
      "00008000400090005000<0002000=000P000`000Q000a000R000b000S000c000T000d000U000e000V000f000W000g00000668066406690665066<0662066=066P066`066Q066a066R066b066S066c066T066d066U066e066V066f066W066g06606068606460696065606<6062606=606P606`606Q606a606R606b606S606c606T606d606U606e606V606f606W606g60606608660466096605660<6602660=660P660`660Q660a660R660b660S660c660T660d660U660e660V660f660W660g660", // 209 F432, 96 operations
      "00008333406699395000<3992066=993P000`333Q606a993R000b939S606c399T000d333U660e399V000f993W660g93900668399400099935066<3332000=939P066`399Q660a939R066b993S660c333T066d399U606e333V066f939W606g99306068939466093335606<9932660=399P606`939Q000a399R606b333S000c993T606d939U066e993V606f399W066g33306608993460693995660<9392606=333P660`993Q066a333R660b399S066c939T660d993U000e939V660f333W000g399", // 210 F4_132, 96 operations
      "00008000400090005000<0002000=000P000`000Q000a000R000b000S000c000T000d000U000e000V000f000W000g00006668666466696665666<6662666=666P666`666Q666a666R666b666S666c666T666d666U666e666V666f666W666g666", // 211 I432, 48 operations
      "00008939460699935660<3332066=399P000`993Q660a399R066b333S606c939T000d399U066e939V606f333W660g993", // 212 P4_332, 24 operations
      "00008393460693395660<9992066=933P000`339Q660a933R066b999S606c393T000d933U066e393V606f999W660g339", // 213 P4_132, 24 operations
      "00008393460693395006<3332600=399P000`339Q660a933R600b333S060c939T000d933U066e393V060f333W006g99306668939406099935660<9992066=933P666`993Q006a399R066b999S606c393T666d399U600e939V606f999W660g339", // 214 I4_132, 48 operations
      "0000:0004000;0005000>0002000?000P000h000Q000i000R000j000S000k000T000l000U000m000V000n000W000o000", // 215 P-43m, 24 operations
      "0000:0004000;0005000>0002000?000P000h000Q000i000R000j000S000k000T000l000U000m000V000n000W000o0000066:0664066;0665066>0662066?066P066h066Q066i066R066j066S066k066T066l066U066m066V066n066W066o0660606:6064606;6065606>6062606?606P606h606Q606i606R606j606S606k606T606l606U606m606V606n606W606o6060660:6604660;6605660>6602660?660P660h660Q660i660R660j660S660k660T660l660U660m660V660n660W660o660", // 216 F-43m, 96 operations
      "0000:0004000;0005000>0002000?000P000h000Q000i000R000j000S000k000T000l000U000m000V000n000W000o0000666:6664666;6665666>6662666?666P666h666Q666i666R666j666S666k666T666l666U666m666V666n666W666o666", // 217 I-43m, 48 operations
      "0000:6664000;6665000>6662000?666P000h666Q000i666R000j666S000k666T000l666U000m666V000n666W000o666", // 218 P-43n, 24 operations
      "0000:6004660;0605000>6002660?060P000h060Q066i006R000j060S066k006T000l006U606m600V000n006W606o6000066:6664606;0065066>6662606?006P066h006Q000i060R066j006S000k060T066l060U660m666V066n060W660o6660606:0064066;6665606>0062066?666P606h666Q660i600R606j666S660k600T606l600U000m006V606n600W000o0060660:0604000;6005660>0602000?600P660h600Q606i666R660j600S606k666T660l666U066m060V660n666W066o060", // 219 F-43c, 96 operations
      "0000:3934060;9935006>3332066?933P000h339Q006i399R600j333S606k393T000l933U600m939V060n333W660o3390666:9394606;3395660>9992600?399P666h993Q660i933R066j999S060k939T666l399U066m393V606n999W006o993", // 220 I-43d, 48 operations
      "000010008000:000400070009000;00050006000<000>00020003000=000?000P000X000`000h000Q000Y000a000i000R000Z000b000j000S000[000c000k000T000\\000d000l000U000]000e000m000V000^000f000n000W000_000g000o000", // 221 Pm-3m, 48 operations
      "00008000400090005000<0002000=000P000`000Q000a000R000b000S000c000T000d000U000e000V000f000W000g0001666:6667666;6666666>6663666?666X666h666Y666i666Z666j666[666k666\\666l666]666m666^666n666_666o666", // 222 Pn-3n, 48 operations
      "000010008666:666400070009666;66650006000<666>66620003000=666?666P000X000`666h666Q000Y000a666i666R000Z000b666j666S000[000c666k666T000\\000d666l666U000]000e666m666V000^000f666n666W000_000g666o666", // 223 Pm-3n, 48 operations
      "00008666400096665000<6662000=666P000`666Q000a666R000b666S000c666T000d666U000e666V000f666W000g6661666:0007666;0006666>0003666?000X666h000Y666i000Z666j000[666k000\\666l000]666m000^666n000_666o000", // 224 Pn-3m, 48 operations
      "000010008000:000400070009000;00050006000<000>00020003000=000?000P000X000`000h000Q000Y000a000i000R000Z000b000j000S000[000c000k000T000\\000d000l000U000]000e000m000V000^000f000n000W000_000g000o000006610668066:066406670669066;06650666066<066>06620663066=066?066P066X066`066h066Q066Y066a066i066R066Z066b066j066S066[066c066k066T066\\066d066l066U066]066e066m066V066^066f066n066W066_066g066o066060616068606:606460676069606;60656066606<606>60626063606=606?606P606X606`606h606Q606Y606a606i606R606Z606b606j606S606[606c606k606T606\\606d606l606U606]606e606m606V606^606f606n606W606_606g606o606066016608660:660466076609660;66056606660<660>66026603660=660?660P660X660`660h660Q660Y660a660i660R660Z660b660j660S660[660c660k660T660\\660d660l660U660]660e660m660V660^660f660n660W660_660g660o660", // 225 Fm-3m, 192 operations
      "000010008600:600466076609060;06050006000<600>60026603660=060?060P000X000`060h060Q066Y066a006i006R000Z000b060j060S066[066c006k006T000\\000d006l006U606]606e600m600V000^000f006n006W606_606g600o600006610668666:666460676069006;00650666066<666>66626063606=006?006P066X066`006h006Q000Y000a060i060R066Z066b006j006S000[000c060k060T066\\066d060l060U660]660e666m666V066^066f060n060W660_660g666o666060616068006:006406670669666;66656066606<006>00620663066=666?666P606X606`666h666Q660Y660a600i600R606Z606b666j666S660[660c600k600T606\\606d600l600U000]000e006m006V606^606f600n600W000_000g006o006066016608060:060400070009600;60056606660<060>06020003000=600?600P660X660`600h600Q606Y606a666i666R660Z660b600j600S606[606c666k666T660\\660d666l666U066]066e060m060V660^660f666n666W066_066g060o060", // 226 Fm-3c, 192 operations
      "00008333406699395000<3992066=993P000`333Q606a993R000b939S606c399T000d333U660e399V000f993W660g9391333:0007399;6066333>0663399?660X333h000Y939i660Z333j606[939k066\\333l000]993m066^333n660_993o60600668399400099935066<3332000=939P066`399Q660a939R066b993S660c333T066d399U606e333V066f939W606g9931399:0667333;6606399>0003333?606X399h066Y993i606Z399j660[993k000\\399l066]939m000^399n606_939o66006068939466093335606<9932660=399P606`939Q000a399R606b333S000c993T606d939U066e993V606f399W066g3331939:6067993;0006939>6603993?066X939h606Y333i066Z939j000[333k660\\939l606]399m660^939n066_399o00006608993460693995660<9392606=333P660`993Q066a333R660b399S066c939T660d993U000e939V660f333W000g3991993:6607939;0666993>6063939?000X993h660Y399i000Z993j066[399k606\\993l660]333m606^993n000_333o066", // 227 Fd-3m, 192 operations
      "00008333406699395000<3992066=993P000`333Q606a993R000b939S606c399T000d333U660e399V000f993W660g9391933:6007999;0066933>6663999?060X933h600Y339i060Z933j006[339k666\\933l600]393m666^933n060_393o00600668399400099935066<3332000=939P066`399Q660a939R066b993S660c333T066d399U606e333V066f939W606g9931999:6667933;0606999>6003933?006X999h666Y393i006Z999j060[393k600\\999l666]339m600^999n006_339o06006068939466093335606<9932660=399P606`939Q000a399R606b333S000c993T606d939U066e993V606f399W066g3331339:0067393;6006339>0603393?666X339h006Y933i666Z339j600[933k060\\339l006]999m060^339n666_999o60006608993460693995660<9392606=333P660`993Q066a333R660b399S066c939T660d993U000e939V660f333W000g3991393:0607339;6666393>0063339?600X393h060Y999i600Z393j666[999k006\\393l060]933m006^393n600_933o666", // 228 Fd-3c, 192 operations
      "000010008000:000400070009000;00050006000<000>00020003000=000?000P000X000`000h000Q000Y000a000i000R000Z000b000j000S000[000c000k000T000\\000d000l000U000]000e000m000V000^000f000n000W000_000g000o000066616668666:666466676669666;66656666666<666>66626663666=666?666P666X666`666h666Q666Y666a666i666R666Z666b666j666S666[666c666k666T666\\666d666l666U666]666e666m666V666^666f666n666W666_666g666o666", // 229 Im-3m, 96 operations
      "000010008393:393460676069339;33950066006<333>33326003600=399?399P000X000`339h339Q660Y660a933i933R600Z600b333j333S060[060c939k939T000\\000d933l933U066]066e393m393V060^060f333n333W006_006g993o993066616668939:939406070609993;99356606660<999>99920663066=933?933P666X666`993h993Q006Y006a399i399R066Z066b999j999S606[606c393k393T666\\666d399l399U600]600e939m939V606^606f999n999W660_660g339o339", // 230 Ia-3d, 96 operations
  };
}
