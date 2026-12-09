/*
  JWildfire - an image and animation processor written in Java 
  Copyright (C) 1995-2012 Andreas Maschke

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

public enum ColorType {
  UNSET, NONE, DIFFUSION, TARGET, TARGETG, DISTANCE, CYCLIC,
  // diffusion variants (see diffuse()): Color = target, Speed = how much of the old colour is kept, as with DIFFUSION
  MIRROR, PINGPONG,
  // spatial pattern types (see TransformationPatternColorStep): Color = phase, Speed = frequency
  RADIAL, ANGULAR, SPIRAL, CHECKER, MOSAIC, VORONOI,
  // more diffusion variants
  OPPOSITE, CIRCULAR, GEOMETRIC, QUADRATIC, CONTRAST, LIGHTEN, DARKEN;

  /** the types added after CYCLIC, in the order the editor lists them */
  public static ColorType[] getExtendedTypes() {
    return new ColorType[] { MIRROR, OPPOSITE, CIRCULAR, LIGHTEN, DARKEN, PINGPONG, CONTRAST, GEOMETRIC, QUADRATIC, RADIAL, ANGULAR, SPIRAL, CHECKER, MOSAIC, VORONOI };
  }

  /** the colour index is laid out as a pattern by TransformationPatternColorStep (PINGPONG, CONTRAST: only their lookup) */
  public boolean isPattern() {
    return this == PINGPONG || this == CONTRAST || this == RADIAL || this == ANGULAR || this == SPIRAL || this == CHECKER || this == MOSAIC || this == VORONOI;
  }

  /** the colour is carried from point to point by diffuse() */
  public boolean isDiffusionVariant() {
    return this == MIRROR || this == PINGPONG || this == OPPOSITE || this == CIRCULAR || this == GEOMETRIC || this == QUADRATIC || this == CONTRAST
        || this == LIGHTEN || this == DARKEN;
  }

  private static final double GEO_OFFSET = 0.1;

  /**
   * The new colour index from the incoming one, for the diffusion variants. pKeep = (1 + Speed) / 2 is the
   * share of the old colour (as in DIFFUSION), pTarget = the xform's Color. Every variant shrinks differences
   * between incoming colours by at least the factor keep (on the gradient circle for OPPOSITE and CIRCULAR),
   * so, as with DIFFUSION, the colour of a point is decided by the last few xforms it went through:
   * <ul>
   * <li>DIFFUSION (for reference): keep * c + (1 - keep) * target</li>
   * <li>MIRROR: the same with the incoming colour flipped (1 - c): each piece reverses the order of the
   * colours inside it, so nested pieces meet in the same colour</li>
   * <li>OPPOSITE: the incoming colour is moved half way round the gradient (c + 1/2), then blended as
   * CIRCULAR: nested levels alternate between the two halves of the gradient</li>
   * <li>CIRCULAR: blends towards the target the short way round the gradient (its ends joined), so colours
   * near both ends blend across the ends instead of through the middle - for cyclic gradients</li>
   * <li>LIGHTEN: max(target, DIFFUSION): colours can only move up the gradient from the target; where the
   * incoming colour is lower the piece takes the flat target colour</li>
   * <li>DARKEN: min(target, DIFFUSION): the same downwards</li>
   * <li>PINGPONG: plain DIFFUSION; the gradient is read forward and then backward</li>
   * <li>CONTRAST: plain DIFFUSION; the gradient is read through a steep S-curve (smoothstep applied twice),
   * which pushes the colours apart towards its ends</li>
   * <li>GEOMETRIC: weighted geometric mean (c + 0.1)^keep * (target + 0.1)^(1 - keep) - 0.1: colours bunch
   * towards the start of the gradient</li>
   * <li>QUADRATIC: weighted quadratic mean sqrt(keep c^2 + (1 - keep) target^2): colours bunch towards the
   * end of the gradient</li>
   * </ul>
   */
  public double diffuse(double c, double pKeep, double pTarget) {
    double keep = pKeep < 0.0 ? 0.0 : (pKeep > 1.0 ? 1.0 : pKeep);
    double t = pTarget;
    if (Double.isNaN(c) || Double.isInfinite(c)) {
      c = t;
    }
    double r;
    switch (this) {
      case MIRROR:
        r = keep * (1.0 - c) + (1.0 - keep) * t;
        break;
      case OPPOSITE:
        r = circularBlend(c + 0.5, keep, t);
        break;
      case CIRCULAR:
        r = circularBlend(c, keep, t);
        break;
      case LIGHTEN:
        r = Math.max(t, keep * c + (1.0 - keep) * t);
        break;
      case DARKEN:
        r = Math.min(t, keep * c + (1.0 - keep) * t);
        break;
      case GEOMETRIC: {
        // geometric mean of (c + 0.1) and (target + 0.1), so a target at 0 does not swallow everything
        double a = Math.max(c, 0.0) + GEO_OFFSET, b = Math.max(t, 0.0) + GEO_OFFSET;
        r = Math.exp(keep * Math.log(a) + (1.0 - keep) * Math.log(b)) - GEO_OFFSET;
        break;
      }
      case QUADRATIC:
        r = Math.sqrt(keep * c * c + (1.0 - keep) * t * t);
        break;
      case CONTRAST:
      case PINGPONG:
      default:
        r = keep * c + (1.0 - keep) * t;
        break;
    }
    return r < 0.0 ? 0.0 : (r > 1.0 ? 1.0 : r);
  }

  /** c moved towards t by the share (1 - keep) of the shorter way round the circle 0..1, result in [0, 1) */
  private static double circularBlend(double c, double keep, double t) {
    double d = t - c;
    d -= Math.rint(d);
    double r = c + (1.0 - keep) * d;
    r -= Math.floor(r);
    return r;
  }
}
