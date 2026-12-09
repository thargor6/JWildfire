/*
  JWildfire - an image and animation processor written in Java
  Copyright (C) 1995-2026 Andreas Maschke

  This is free software; you can redistribute it and/or modify it under the terms of the GNU Lesser
  General Public License as published by the Free Software Foundation; either version 2.1 of the
  License, or (at your option) any later version.
*/
package org.jwildfire.create.tina.variation;

import org.jwildfire.create.tina.base.XForm;
import org.jwildfire.create.tina.base.XYZPoint;
import org.jwildfire.create.tina.variation.FlameTransformationContext;
import org.jwildfire.create.tina.variation.VariationFunc;
import org.jwildfire.create.tina.variation.VariationFuncType;

/**
 * friezeGroups v1.1: the seven frieze groups (strip patterns along the x axis, the axis at y = 0).
 *
 * <p>period is the length of the shortest translation of the group. The groups, with their elements in one
 * period (each also with every translation by a whole number of periods):
 * <ul>
 * <li>1 p1 (hop): translations only</li>
 * <li>2 p11g (step): glide (x, y) to (x + 1/2, -y)</li>
 * <li>3 p1m1 (sidestep): vertical mirrors at x = 0 and x = 1/2</li>
 * <li>4 p2 (spinning hop): half-turns about (0, 0) and (1/2, 0)</li>
 * <li>5 p2mm (spinning jump): vertical mirrors at x = 0 and x = 1/2, the horizontal mirror y = 0, half-turns</li>
 * <li>6 p11m (jump): the horizontal mirror y = 0</li>
 * <li>7 p2mg (spinning sidestep): vertical mirrors at x = 1/4 and x = 3/4, glide (x + 1/2, -y), half-turns
 * about (0, 0) and (1/2, 0)</li>
 * </ul>
 * (x in units of period). Each number keeps the symmetry type it had in v1.0.
 *
 * <p>Modes:
 * <ul>
 * <li>0 copy (default): a random element of the group, placed in a random period of a block of cells periods
 * centred on the origin. The block is fixed, so the result never drifts, also in ordinary transforms. As a
 * final transform it turns any flame into a frieze.</li>
 * <li>1 fold: deterministic, into one fundamental domain of the group (translations included), next to the
 * origin. The fold is invariant under every element of the group; for kaleidoscopic IFS.</li>
 * <li>2 legacy: exactly the v1.0 code, for flames made with it (it folds within each period and keeps the
 * period, so it applies no translation, and group 1 is the identity).</li>
 * </ul>
 * z is passed through.
 */
public class FriezeGroupsFunc extends VariationFunc {
  private static final long serialVersionUID = 2L;

  private static final String PARAM_GROUP = "group";
  private static final String PARAM_PERIOD = "period";
  private static final String PARAM_MODE = "mode";
  private static final String PARAM_CELLS = "cells";

  private static final String[] paramNames = { PARAM_GROUP, PARAM_PERIOD, PARAM_MODE, PARAM_CELLS };

  public static final int MODE_COPY = 0;
  public static final int MODE_FOLD = 1;
  public static final int MODE_LEGACY = 2;

  /**
   * The elements of each group in one period: {sx, sy, tx} for (x, y) to (sx x + tx, sy y), x in periods.
   * Index = group number - 1.
   */
  private static final double[][][] ELEMENTS = {
      { { 1, 1, 0 } }, // 1 p1
      { { 1, 1, 0 }, { 1, -1, 0.5 } }, // 2 p11g
      { { 1, 1, 0 }, { -1, 1, 0 } }, // 3 p1m1
      { { 1, 1, 0 }, { -1, -1, 0 } }, // 4 p2
      { { 1, 1, 0 }, { -1, 1, 0 }, { 1, -1, 0 }, { -1, -1, 0 } }, // 5 p2mm
      { { 1, 1, 0 }, { 1, -1, 0 } }, // 6 p11m
      { { 1, 1, 0 }, { -1, -1, 0 }, { -1, 1, 0.5 }, { 1, -1, 0.5 } } // 7 p2mg
  };

  private static final String[] NAMES = { "p1 (hop)", "p11g (step)", "p1m1 (sidestep)", "p2 (spinning hop)", "p2mm (spinning jump)", "p11m (jump)", "p2mg (spinning sidestep)" };

  private int group = 5;
  private double period = 1.0;
  private int mode = MODE_COPY;
  private int cells = 9;

  private int clamp(int val, int min, int max) {
    return Math.max(min, Math.min(max, val));
  }

  @Override
  public void transform(FlameTransformationContext pContext, XForm pXForm, XYZPoint pAffineTP, XYZPoint pVarTP, double pAmount) {
    if (mode == MODE_LEGACY) {
      legacy(pAffineTP, pVarTP, pAmount);
      return;
    }
    double p = (period == 0.0) ? 1.0 : period;
    double x = pAffineTP.x / p;
    double y = pAffineTP.y / p;
    double[] r = new double[2];
    if (mode == MODE_FOLD) {
      fold(group, x, y, r);
    }
    else {
      copy(group, cells, x, y, pContext.random(), pContext.random(), r);
    }
    pVarTP.x += r[0] * p * pAmount;
    pVarTP.y += r[1] * p * pAmount;
    pVarTP.z += pAffineTP.z * pAmount;
  }

  /**
   * One random copy: element k of the group (chosen by u1), then the translation that puts it into period n of
   * the block (chosen by u2), the block running from -cells / 2 to cells / 2 periods. Coordinates in periods.
   */
  public static void copy(int pGroup, int pCells, double x, double y, double u1, double u2, double[] out) {
    double[][] el = ELEMENTS[pGroup - 1];
    int k = (int) (u1 * el.length);
    if (k >= el.length) {
      k = el.length - 1;
    }
    double[] e = el[k];
    double gx = e[0] * x + e[2];
    double gy = e[1] * y;
    int c = pCells < 1 ? 1 : pCells;
    int n = (int) (u2 * c);
    if (n >= c) {
      n = c - 1;
    }
    // translate by a whole number of periods into period n of the block
    double lo = -0.5 * c;
    gx = gx - Math.floor(gx - lo) + n;
    out[0] = gx;
    out[1] = gy;
  }

  /**
   * The fold into the fundamental domain next to the origin (coordinates in periods). The domains:
   * p1 [0, 1) x R; p11g [0, 1/2) x R; p1m1 [0, 1/2] x R; p2 [0, 1/2] x R (with the half-turn about (1/2, 0)
   * on its edge); p2mm [0, 1/2] x [0, inf); p11m [0, 1) x [0, inf); p2mg [1/4, 3/4] x [0, inf).
   */
  public static void fold(int pGroup, double x, double y, double[] out) {
    double fx = x - Math.floor(x); // translations: into [0, 1)
    double fy = y;
    switch (pGroup) {
      case 2: // glide: [1/2, 1) goes back by the glide
        if (fx >= 0.5) {
          fx -= 0.5;
          fy = -fy;
        }
        break;
      case 3: // mirrors at 0 and 1/2
        if (fx > 0.5) {
          fx = 1.0 - fx;
        }
        break;
      case 4: // half-turn about (1/2, 0)
        if (fx > 0.5) {
          fx = 1.0 - fx;
          fy = -fy;
        }
        break;
      case 5: // mirrors at 0, 1/2 and y = 0
        if (fx > 0.5) {
          fx = 1.0 - fx;
        }
        if (fy < 0.0) {
          fy = -fy;
        }
        break;
      case 6: // mirror y = 0
        if (fy < 0.0) {
          fy = -fy;
        }
        break;
      case 7: // mirrors at 1/4 and 3/4, then the half-turn about (1/2, 0) for y < 0
        if (fx < 0.25) {
          fx = 0.5 - fx;
        }
        else if (fx > 0.75) {
          fx = 1.5 - fx;
        }
        if (fy < 0.0) {
          fx = 1.0 - fx;
          fy = -fy;
        }
        break;
      default: // 1: translations only
        break;
    }
    out[0] = fx;
    out[1] = fy;
  }

  /** the v1.0 transform, unchanged */
  private void legacy(XYZPoint pAffineTP, XYZPoint pVarTP, double pAmount) {
    double p = (period == 0.0) ? 1.0 : period;

    double x = pAffineTP.x / p;
    double y = pAffineTP.y / p;

    double cell = Math.floor(x);
    double lx = x - cell;
    double ly = y;

    switch (group) {
      case 1:
        break;
      case 2:
        if (Math.abs((long) cell) % 2L == 1L) {
          ly = -ly;
        }
        break;
      case 3:
        if (lx > 0.5) {
          lx = 1.0 - lx;
        }
        break;
      case 4:
        if (Math.abs((long) cell) % 2L == 1L) {
          lx = 1.0 - lx;
          ly = -ly;
        }
        break;
      case 5:
        if (lx > 0.5) {
          lx = 1.0 - lx;
        }
        if (ly < 0.0) {
          ly = -ly;
        }
        break;
      case 6:
        if (ly < 0.0) {
          ly = -ly;
        }
        break;
      case 7:
        if (lx > 0.5) {
          lx = 1.0 - lx;
          ly = -ly;
        }
        if (Math.abs((long) cell) % 2L == 1L) {
          ly = -ly;
        }
        break;
      default:
        break;
    }

    pVarTP.x += ((cell + lx) * p) * pAmount;
    pVarTP.y += (ly * p) * pAmount;
    pVarTP.z += pAffineTP.z * pAmount;
  }

  /** the elements of group pGroup (1..7) in one period, {sx, sy, tx} each (for tests) */
  public static double[][] elements(int pGroup) {
    double[][] el = ELEMENTS[pGroup - 1];
    double[][] res = new double[el.length][];
    for (int i = 0; i < el.length; i++) {
      res[i] = new double[] { el[i][0], el[i][1], el[i][2] };
    }
    return res;
  }

  public static String groupName(int pGroup) {
    return NAMES[pGroup - 1];
  }

  @Override
  public String[] getParameterNames() {
    return paramNames;
  }

  @Override
  public Object[] getParameterValues() {
    return new Object[] { group, period, mode, cells };
  }

  @Override
  public void setParameter(String pName, double pValue) {
    if (PARAM_GROUP.equalsIgnoreCase(pName)) {
      group = clamp((int) pValue, 1, 7);
    }
    else if (PARAM_PERIOD.equalsIgnoreCase(pName)) {
      period = pValue;
    }
    else if (PARAM_MODE.equalsIgnoreCase(pName)) {
      mode = clamp((int) Math.round(pValue), 0, 2);
    }
    else if (PARAM_CELLS.equalsIgnoreCase(pName)) {
      cells = clamp((int) Math.round(pValue), 1, 1000);
    }
    else {
      throw new IllegalArgumentException(pName);
    }
  }

  @Override
  public String getName() {
    return "friezeGroups";
  }

  @Override
  public void randomize() {
  	group = (int) (Math.random() * 7) + 1;
  	period = Math.random() * 2.0;
  	if (Math.random() < 0.7) {
  		cells = (int) (Math.random() * 6 + 5);
  	} else {
  		cells = (int) (Math.random() * 1000);
  	}
  }

  @Override
  public VariationFuncType[] getVariationTypes() {
    return new VariationFuncType[] { VariationFuncType.VARTYPE_2D, VariationFuncType.VARTYPE_3D };
  }
}
