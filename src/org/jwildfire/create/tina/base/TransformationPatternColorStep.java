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
package org.jwildfire.create.tina.base;

import org.jwildfire.create.tina.variation.FlameTransformationContext;

/**
 * Colour types that lay the gradient out in a pattern. They compute the colour index of the point, then
 * hand it to the usual gradient lookup (plain, smooth or gradient map, as for DIFFUSION).
 *
 * For the spatial types Color = phase (where in the gradient the pattern starts), Speed = frequency:
 * <ul>
 * <li>PINGPONG: the colour diffuses as with DIFFUSION (Color = target, Speed = speed), but the gradient is
 * read forward and then backward, so it has no seam where its two ends meet</li>
 * <li>CONTRAST: the colour diffuses as with DIFFUSION, but the gradient is read through an S-curve</li>
 * <li>RADIAL: rings around the origin, 2^(3 Speed) rings per unit (Speed 0: one per unit)</li>
 * <li>ANGULAR: the gradient around the origin, 1 + 11 |Speed| times (sign = direction)</li>
 * <li>SPIRAL: ANGULAR and RADIAL together: spiral arms</li>
 * <li>CHECKER: checkerboard of two gradient colours (Color and Color + 0.5), cells 2^(-3 Speed) wide</li>
 * <li>MOSAIC: square cells, each a random gradient colour</li>
 * <li>VORONOI: irregular cells (nearest of jittered grid points), each a random gradient colour</li>
 * </ul>
 * Positions are those of the transformed point in flame coordinates, so the pattern stays where it is
 * however the xforms move the points.
 */
public final class TransformationPatternColorStep extends AbstractTransformationStep {
  private static final long serialVersionUID = 1L;

  private final TransformationStep lookup;
  private final ColorType type;
  private final double phase;
  private final double freq;
  private final int repeats;

  public TransformationPatternColorStep(XForm pXForm, TransformationStep pLookup) {
    super(pXForm);
    lookup = pLookup;
    type = pXForm.getColorType();
    phase = pXForm.getColor();
    double speed = pXForm.getColorSymmetry();
    freq = Math.pow(2.0, 3.0 * speed);
    int n = 1 + (int) Math.round(Math.abs(speed) * 11.0);
    repeats = speed < 0 ? -n : n;
  }

  @Override
  public void transform(FlameTransformationContext pContext, XYZPoint pAffineT, XYZPoint pVarT, XYZPoint pSrcPoint, XYZPoint pDstPoint) {
    if (pDstPoint.rgbColor) {
      return;
    }
    if (type == ColorType.PINGPONG || type == ColorType.CONTRAST) {
      // the stored index diffuses as with DIFFUSION; only the lookup is remapped
      double stored = pDstPoint.color;
      pDstPoint.color = (type == ColorType.PINGPONG) ? pingPong(stored) : contrast(stored);
      lookup.transform(pContext, pAffineT, pVarT, pSrcPoint, pDstPoint);
      pDstPoint.color = stored;
      return;
    }
    pDstPoint.color = patternIndex(type, pDstPoint.x, pDstPoint.y, phase, freq, repeats);
    lookup.transform(pContext, pAffineT, pVarT, pSrcPoint, pDstPoint);
  }

  /** the colour index 0..1 of a pattern type at (x, y) */
  public static double patternIndex(ColorType pType, double x, double y, double pPhase, double pFreq, int pRepeats) {
    double c;
    switch (pType) {
      case RADIAL:
        c = pPhase + pFreq * Math.sqrt(x * x + y * y);
        break;
      case ANGULAR:
        c = pPhase + pRepeats * Math.atan2(y, x) / (2.0 * Math.PI);
        break;
      case SPIRAL:
        c = pPhase + pRepeats * Math.atan2(y, x) / (2.0 * Math.PI) + Math.abs(pRepeats) * Math.sqrt(x * x + y * y);
        break;
      case CHECKER: {
        long ix = (long) Math.floor(x * pFreq), iy = (long) Math.floor(y * pFreq);
        c = pPhase + (((ix + iy) & 1L) == 0 ? 0.0 : 0.5);
        break;
      }
      case MOSAIC: {
        long ix = (long) Math.floor(x * pFreq), iy = (long) Math.floor(y * pFreq);
        c = pPhase + hash01(ix, iy, 0);
        break;
      }
      case VORONOI: {
        double gx = x * pFreq, gy = y * pFreq;
        long cx = (long) Math.floor(gx), cy = (long) Math.floor(gy);
        double best = Double.MAX_VALUE;
        long bx = cx, by = cy;
        for (long j = cy - 1; j <= cy + 1; j++) {
          for (long i = cx - 1; i <= cx + 1; i++) {
            double px = i + 0.1 + 0.8 * hash01(i, j, 1), py = j + 0.1 + 0.8 * hash01(i, j, 2);
            double d = (px - gx) * (px - gx) + (py - gy) * (py - gy);
            if (d < best) {
              best = d;
              bx = i;
              by = j;
            }
          }
        }
        c = pPhase + hash01(bx, by, 0);
        break;
      }
      default:
        c = pPhase;
        break;
    }
    if (Double.isNaN(c) || Double.isInfinite(c)) {
      return pPhase - Math.floor(pPhase);
    }
    c -= Math.floor(c);
    return c;
  }

  /** steep S-curve (smoothstep applied twice) of the index clamped to [0, 1] */
  public static double contrast(double t) {
    if (Double.isNaN(t)) {
      return 0.5;
    }
    t = t < 0.0 ? 0.0 : (t > 1.0 ? 1.0 : t);
    t = t * t * (3.0 - 2.0 * t);
    return t * t * (3.0 - 2.0 * t);
  }

  /** forward then backward through the gradient: 0 -> 1 -> 0 over one period */
  public static double pingPong(double t) {
    if (Double.isNaN(t) || Double.isInfinite(t)) {
      return 0.0;
    }
    t -= Math.floor(t);
    return t < 0.5 ? 2.0 * t : 2.0 - 2.0 * t;
  }

  /** a well mixed value in [0, 1) for a grid cell */
  private static double hash01(long ix, long iy, long salt) {
    long h = ix * 0x9E3779B97F4A7C15L + iy * 0xC2B2AE3D27D4EB4FL + salt * 0x165667B19E3779F9L;
    h ^= (h >>> 33);
    h *= 0xff51afd7ed558ccdL;
    h ^= (h >>> 33);
    h *= 0xc4ceb9fe1a85ec53L;
    h ^= (h >>> 33);
    return ((h >>> 11) & 0xFFFFFFFFFFFFFL) / (double) 0x10000000000000L;
  }
}
