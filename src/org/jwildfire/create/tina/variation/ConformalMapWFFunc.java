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

import org.jwildfire.create.tina.base.ConformalMapType;
import org.jwildfire.create.tina.base.Flame;
import org.jwildfire.create.tina.base.Layer;
import org.jwildfire.create.tina.base.XForm;
import org.jwildfire.create.tina.base.XYZPoint;
import org.jwildfire.create.tina.render.ConformalMap;

/**
 * GPU form of the conformal post-map (ConformalMap.map: one copy per point). FAFlameWriter puts it into a final
 * transform after the post symmetry when a flame is sent to the GPU renderer (FARender). configure() takes the
 * settings, levels and bounds from the CPU class; the Java transform below is a line-by-line twin of the CUDA
 * code (same random numbers in the same order), so the GPU path can be checked on the CPU. Not registered in
 * VariationFuncList.
 */
public class ConformalMapWFFunc extends VariationFunc implements SupportsGPU {
  private static final long serialVersionUID = 1L;

  public static final String NAME = "post_conformal_map_wf";
  private static final double FAR = 1.0e9;

  private static final String[] paramNames = { "type", "centre_x", "centre_y", "scale", "rotation", "kmin", "levels", "log_q", "qn1", "mmin", "bands", "log_ratio",
      "beta_re", "beta_im", "zoom", "cut", "r0", "r1", "pole_x", "pole_y", "even", "log_accept_max" };
  private static final int TYPE = 0, CX = 1, CY = 2, SCALE = 3, ROT = 4, KMIN = 5, LEVELS = 6, LOGQ = 7, QN1 = 8, MMIN = 9, BANDS = 10, LOGR = 11, BR = 12, BI = 13,
      ZOOM = 14, CUT = 15, R0 = 16, R1 = 17, PX = 18, PY = 19, EVEN = 20, LAM = 21;
  private final double[] v = new double[paramNames.length];

  public ConformalMapWFFunc() {
    v[SCALE] = 1.0;
    v[LEVELS] = 1;
    v[LOGQ] = 1.0;
    v[QN1] = Math.E - 1.0;
    v[BANDS] = 1;
    v[LOGR] = Math.log(4.0);
    v[BR] = 1.0;
    v[R0] = 0.5;
    v[R1] = 2.0;
  }

  /** the type as the number used by the GPU code */
  public static int typeIndex(ConformalMapType pType) {
    return pType == null ? 0 : pType.ordinal();
  }

  /**
   * The variation for a flame's conformal map, viewed at pWidth x pHeight (flame units), plus the weight its
   * samples need ([1], as Double), or null if the flame has no map. The levels, bands and bounds are taken for a
   * view 4 % larger: the GPU's view can be a little larger (rounding of the render size).
   */
  public static Object[] configure(Flame pFlame, int pWidth, int pHeight) {
    Flame mf = pFlame.makeCopy();
    mf.setWidth((int) Math.ceil(pWidth * 1.04));
    mf.setHeight((int) Math.ceil(pHeight * 1.04));
    ConformalMap m = ConformalMap.create(mf, mf.getWidth(), mf.getHeight());
    if (m == null) {
      return null;
    }
    ConformalMapWFFunc f = new ConformalMapWFFunc();
    double[] v = f.v;
    v[TYPE] = typeIndex(pFlame.getConformalType());
    v[CX] = pFlame.getConformalCentreX();
    v[CY] = pFlame.getConformalCentreY();
    double sc = Math.abs(pFlame.getConformalScale());
    v[SCALE] = sc < 1.0e-9 ? 1.0e-9 : sc;
    v[ROT] = pFlame.getConformalRotation();
    double[] lv = m.getLevels();
    v[KMIN] = lv[0];
    v[LEVELS] = lv[1];
    v[LOGQ] = lv[2];
    v[QN1] = lv[3];
    v[MMIN] = lv[4];
    v[BANDS] = lv[5];
    v[LAM] = lv[6];
    double[] d = m.getDrosteParameters();
    v[BR] = d[0];
    v[BI] = d[1];
    v[LOGR] = d[2];
    v[ZOOM] = pFlame.getConformalZoom();
    v[CUT] = pFlame.isConformalCut() ? 1 : 0;
    v[EVEN] = pFlame.isConformalEven() ? 1 : 0;
    double ir = Math.abs(pFlame.getConformalInnerRadius());
    v[R0] = ir < 1.0e-9 ? 1.0e-9 : ir;
    v[R1] = v[R0] * ConformalMap.clampRatio(pFlame.getConformalRatio());
    v[PX] = pFlame.getConformalPoleX() / v[SCALE];
    v[PY] = pFlame.getConformalPoleY() / v[SCALE];
    return new Object[] { f, Double.valueOf(m.getSingleCopyWeight()) };
  }

  @Override
  public void transform(FlameTransformationContext pContext, XForm pXForm, XYZPoint pAffineTP, XYZPoint pVarTP, double pAmount) {
    double[] out = new double[2];
    double r1 = pContext.random(), r2 = pContext.random(), r3 = pContext.random();
    if (apply(pVarTP.x, pVarTP.y, r1, r2, r3, out)) {
      pVarTP.x = out[0];
      pVarTP.y = out[1];
    }
    else {
      pVarTP.x = FAR;
      pVarTP.y = FAR;
      pVarTP.doHide = true;
    }
  }

  /** keep with probability exp(lp) */
  private static boolean accept(double lp, double u) {
    return lp >= 0.0 || u < Math.exp(lp);
  }

  /** the image of (x, y) for the random numbers r1..r3; false if it is not plotted. Mirrors getGPUCode(). */
  public boolean apply(double x, double y, double r1, double r2, double r3, double[] out) {
    int type = (int) Math.round(v[TYPE]);
    boolean even = v[EVEN] > 0.5;
    double s = v[SCALE];
    double rot = Math.toRadians(v[ROT]);
    double cr = Math.cos(rot), sr = Math.sin(rot);
    double dx = x - v[CX], dy = y - v[CY];
    double zx = dx / s, zy = dy / s;
    double wx = zx, wy = zy;
    double lj = 0.0;
    boolean keep = true;
    if (type == 1) {
      // Droste
      double r = Math.sqrt(dx * dx + dy * dy);
      if (r < 1.0e-30 || (v[CUT] > 0.5 && (r < v[R0] || r >= v[R1]))) {
        keep = false;
        r = 1.0;
      }
      double zr = Math.log(r / s) + v[ZOOM] * v[LOGR], zi = Math.atan2(dy, dx);
      lj = 2.0 * (v[BR] - 1.0) * zr - 2.0 * v[BI] * zi;
      double j = Math.floor(Math.log1p(r1 * v[QN1]) / v[LOGQ]);
      if (j > v[LEVELS] - 1.0) {
        j = v[LEVELS] - 1.0;
      }
      zr += (v[KMIN] + j) * v[LOGR];
      double ar = v[BR] * zr - v[BI] * zi, ai = v[BR] * zi + v[BI] * zr;
      if (ar > 80.0) {
        keep = false;
        ar = 0.0;
      }
      double e = Math.exp(ar);
      wx = e * Math.cos(ai);
      wy = e * Math.sin(ai);
    }
    else if (type == 2) {
      // log
      double q = zx * zx + zy * zy;
      if (q < 1.0e-30) {
        keep = false;
        q = 1.0;
      }
      lj = -Math.log(q);
      double m = v[MMIN] + Math.floor(r2 * v[BANDS]);
      if (m > v[MMIN] + v[BANDS] - 1.0) {
        m = v[MMIN] + v[BANDS] - 1.0;
      }
      wx = 0.5 * Math.log(q);
      wy = Math.atan2(zy, zx) + 2.0 * Math.PI * m;
    }
    else if (type == 3) {
      // exp
      if (zx > 80.0) {
        keep = false;
        zx = 0.0;
      }
      lj = 2.0 * zx;
      double e = Math.exp(zx);
      wx = e * Math.cos(zy);
      wy = e * Math.sin(zy);
    }
    else if (type == 4) {
      // Moebius w = b z / (b - z)
      double pr = v[PX], pi = v[PY];
      double b2 = pr * pr + pi * pi;
      if (b2 >= 1.0e-18) {
        double nr = pr * zx - pi * zy, ni = pr * zy + pi * zx;
        double dr = pr - zx, di = pi - zy;
        double dd = dr * dr + di * di;
        if (dd < 1.0e-30) {
          keep = false;
          dd = 1.0;
        }
        lj = 2.0 * Math.log(b2) - 2.0 * Math.log(dd);
        wx = (nr * dr + ni * di) / dd;
        wy = (ni * dr - nr * di) / dd;
      }
    }
    else if (type == 5) {
      // inversion w = 1 / conj(z)
      double q = zx * zx + zy * zy;
      if (q < 1.0e-30) {
        keep = false;
        q = 1.0;
      }
      lj = -2.0 * Math.log(q);
      wx = zx / q;
      wy = zy / q;
    }
    // even brightness: keep with probability J / Jmax (Droste: (J / Q^k) / max)
    if (even && !accept(lj - v[LAM], r3)) {
      keep = false;
    }
    out[0] = v[CX] + s * (cr * wx - sr * wy);
    out[1] = v[CY] + s * (sr * wx + cr * wy);
    return keep;
  }

  @Override
  public String getGPUCode(FlameTransformationContext context) {
    String P = "__" + NAME + "_";
    StringBuilder b = new StringBuilder();
    b.append("{\n");
    b.append("  float pcm_r1 = RANDFLOAT(), pcm_r2 = RANDFLOAT(), pcm_r3 = RANDFLOAT();\n");
    b.append("  int pcm_type = lroundf(" + P + "type);\n");
    b.append("  int pcm_even = " + P + "even > 0.5f;\n");
    b.append("  float pcm_s = " + P + "scale;\n");
    b.append("  float pcm_rot = " + P + "rotation * PI / 180.0f;\n");
    b.append("  float pcm_cr = cosf(pcm_rot), pcm_sr = sinf(pcm_rot);\n");
    b.append("  float pcm_dx = __px - " + P + "centre_x, pcm_dy = __py - " + P + "centre_y;\n");
    b.append("  float pcm_zx = pcm_dx / pcm_s, pcm_zy = pcm_dy / pcm_s;\n");
    b.append("  float pcm_wx = pcm_zx, pcm_wy = pcm_zy;\n");
    b.append("  float pcm_lj = 0.0f;\n");
    b.append("  int pcm_keep = 1;\n");
    b.append("  if (pcm_type == 1) {\n");
    b.append("    float pcm_r = sqrtf(pcm_dx * pcm_dx + pcm_dy * pcm_dy);\n");
    b.append("    if (pcm_r < 1.0e-30f || (" + P + "cut > 0.5f && (pcm_r < " + P + "r0 || pcm_r >= " + P + "r1))) { pcm_keep = 0; pcm_r = 1.0f; }\n");
    b.append("    float pcm_zr = logf(pcm_r / pcm_s) + " + P + "zoom * " + P + "log_ratio, pcm_zi = atan2f(pcm_dy, pcm_dx);\n");
    b.append("    pcm_lj = 2.0f * (" + P + "beta_re - 1.0f) * pcm_zr - 2.0f * " + P + "beta_im * pcm_zi;\n");
    b.append("    float pcm_j = floorf(log1pf(pcm_r1 * " + P + "qn1) / " + P + "log_q);\n");
    b.append("    if (pcm_j > " + P + "levels - 1.0f) pcm_j = " + P + "levels - 1.0f;\n");
    b.append("    pcm_zr += (" + P + "kmin + pcm_j) * " + P + "log_ratio;\n");
    b.append("    float pcm_ar = " + P + "beta_re * pcm_zr - " + P + "beta_im * pcm_zi, pcm_ai = " + P + "beta_re * pcm_zi + " + P + "beta_im * pcm_zr;\n");
    b.append("    if (pcm_ar > 80.0f) { pcm_keep = 0; pcm_ar = 0.0f; }\n");
    b.append("    float pcm_e = expf(pcm_ar);\n");
    b.append("    pcm_wx = pcm_e * cosf(pcm_ai); pcm_wy = pcm_e * sinf(pcm_ai);\n");
    b.append("  }\n");
    b.append("  else if (pcm_type == 2) {\n");
    b.append("    float pcm_q = pcm_zx * pcm_zx + pcm_zy * pcm_zy;\n");
    b.append("    if (pcm_q < 1.0e-30f) { pcm_keep = 0; pcm_q = 1.0f; }\n");
    b.append("    pcm_lj = -logf(pcm_q);\n");
    b.append("    float pcm_m = " + P + "mmin + floorf(pcm_r2 * " + P + "bands);\n");
    b.append("    if (pcm_m > " + P + "mmin + " + P + "bands - 1.0f) pcm_m = " + P + "mmin + " + P + "bands - 1.0f;\n");
    b.append("    pcm_wx = 0.5f * logf(pcm_q); pcm_wy = atan2f(pcm_zy, pcm_zx) + 2.0f * PI * pcm_m;\n");
    b.append("  }\n");
    b.append("  else if (pcm_type == 3) {\n");
    b.append("    if (pcm_zx > 80.0f) { pcm_keep = 0; pcm_zx = 0.0f; }\n");
    b.append("    pcm_lj = 2.0f * pcm_zx;\n");
    b.append("    float pcm_e = expf(pcm_zx);\n");
    b.append("    pcm_wx = pcm_e * cosf(pcm_zy); pcm_wy = pcm_e * sinf(pcm_zy);\n");
    b.append("  }\n");
    b.append("  else if (pcm_type == 4) {\n");
    b.append("    float pcm_pr = " + P + "pole_x, pcm_pi = " + P + "pole_y;\n");
    b.append("    float pcm_b2 = pcm_pr * pcm_pr + pcm_pi * pcm_pi;\n");
    b.append("    if (pcm_b2 >= 1.0e-18f) {\n");
    b.append("      float pcm_nr = pcm_pr * pcm_zx - pcm_pi * pcm_zy, pcm_ni = pcm_pr * pcm_zy + pcm_pi * pcm_zx;\n");
    b.append("      float pcm_dr = pcm_pr - pcm_zx, pcm_di = pcm_pi - pcm_zy;\n");
    b.append("      float pcm_dd = pcm_dr * pcm_dr + pcm_di * pcm_di;\n");
    b.append("      if (pcm_dd < 1.0e-30f) { pcm_keep = 0; pcm_dd = 1.0f; }\n");
    b.append("      pcm_lj = 2.0f * logf(pcm_b2) - 2.0f * logf(pcm_dd);\n");
    b.append("      pcm_wx = (pcm_nr * pcm_dr + pcm_ni * pcm_di) / pcm_dd; pcm_wy = (pcm_ni * pcm_dr - pcm_nr * pcm_di) / pcm_dd;\n");
    b.append("    }\n");
    b.append("  }\n");
    b.append("  else if (pcm_type == 5) {\n");
    b.append("    float pcm_q = pcm_zx * pcm_zx + pcm_zy * pcm_zy;\n");
    b.append("    if (pcm_q < 1.0e-30f) { pcm_keep = 0; pcm_q = 1.0f; }\n");
    b.append("    pcm_lj = -2.0f * logf(pcm_q);\n");
    b.append("    pcm_wx = pcm_zx / pcm_q; pcm_wy = pcm_zy / pcm_q;\n");
    b.append("  }\n");
    b.append("  if (pcm_even) {\n");
    b.append("    float pcm_lp = pcm_lj - " + P + "log_accept_max;\n");
    b.append("    if (pcm_lp < 0.0f && !(pcm_r3 < expf(pcm_lp))) pcm_keep = 0;\n");
    b.append("  }\n");
    b.append("  if (pcm_keep) {\n");
    b.append("    __px = " + P + "centre_x + pcm_s * (pcm_cr * pcm_wx - pcm_sr * pcm_wy);\n");
    b.append("    __py = " + P + "centre_y + pcm_s * (pcm_sr * pcm_wx + pcm_cr * pcm_wy);\n");
    b.append("  }\n");
    b.append("  else {\n");
    b.append("    __px = 1.0e9f;\n");
    b.append("    __py = 1.0e9f;\n");
    b.append("  }\n");
    b.append("}\n");
    return b.toString();
  }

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

  /** copied directly: made only by FAFlameWriter, not registered in VariationFuncList */
  @Override
  public VariationFunc makeCopy() {
    ConformalMapWFFunc c = new ConformalMapWFFunc();
    System.arraycopy(v, 0, c.v, 0, v.length);
    return c;
  }

  @Override
  public int getPriority() {
    return 1;
  }

  @Override
  public void init(FlameTransformationContext pContext, Layer pLayer, XForm pXForm, double pAmount) {
    // configure() has done it
  }

  @Override
  public VariationFuncType[] getVariationTypes() {
    return new VariationFuncType[] { VariationFuncType.VARTYPE_2D, VariationFuncType.VARTYPE_POST, VariationFuncType.VARTYPE_SUPPORTS_GPU };
  }
}
