/*
  JWildfire - an image and animation processor written in Java
  Copyright (C) 1995-2016 Andreas Maschke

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

/*
  inversion3D v2.1 - 3D generalization of the "inversion" variation by CozyG (Gregg Helt, 2017),
  see "Inversive Diversions and Diversive Inversions", Bridges 2017.

  Generalized sphere/shape inversion about a center C:
    Q = P - C, S = intersection of the ray from C through P with the boundary surface
    P' = C + (dS(C,S)^2 / dP(C,P)^2) * Q
  where dS / dP are (pseudo) p-norms in R^3.

  The boundary surface is star-shaped about C and given by a radial function R(direction).
  Shape indices 0..6 mirror the 2D variation's shapes:
    0 SPHERE          radius = scale
    1 ELLIPSOID       semi-axes a, b, c (times scale)
    2 HYPERBOLOID     one sheet, x^2/a^2 + y^2/b^2 - z^2/c^2 = 1 (times scale); rays that never hit it are "uninverted"
    3 POLYHEDRON      regular solid, a = face count (4, 6, 8, 12, 20), circumradius = scale;
                      truncate cuts the vertices with the dual's planes: 0 = none, 1 = rectified
                      (tetra -> octahedron, cube/octa -> cuboctahedron, dodeca/icosa -> icosidodecahedron),
                      in between = truncated solids, beyond 1 heads towards the dual
    4 RHODONEA        spherical rose: r = cos(k*theta)*cos(d*latitude) + c, k = a/b (times scale)
    5 SUPERELLIPSOID  Barr superellipsoid, semi-axes a, b, c, horizontal exponent d, vertical exponent e
    6 SUPERSHAPE      radial Gielis product g(theta; m=c) * g(latitude; m=m2), with a, b, n1=d, n2=e, n3=f
    7 CYLINDER        capped cylinder, radius = scale, half-height = a * scale

  morph (0..1) blends the radial function of shape into that of shape2 (both share a..f, m2, truncate).
  The shape orientation is given by rotation (about z, as in the 2D variation), tilt_x and tilt_y, in units of pi.

  color_measure:
    0 normal coloring, 1 dst distance from boundary, 2 src distance from boundary, 3 dst distance from src,
    4 radial difference (inversion factor relative to plain sphere inversion), 5 boundary facet
    (polyhedron face / cylinder side+caps / octant), 6 boundary azimuth, 7 log depth ln(|Q| / R)
  The measured value is mapped to [0,1] through color_low_threshold..color_high_threshold
  (color_gradient 1 = clamp, 2 = wrap).

  Only the parameters that apply to the current settings are shown in the editor: a..f, m2 and truncate
  only for the shapes that read them (shape, and shape2 when morph != 0), rotation/tilt only when the
  boundary is not a plain sphere or the coloring depends on it, ring_scale only with a ring mode,
  shape_thickness only with draw_shape, the color mapping only with a color measure. Hidden parameters
  keep their values and have no effect.

  Written without inner classes, generics or static imports so it can also be pasted into custom_wf_full.
  Supports GPU rendering (FARender) through getGPUCode / getGPUFunctions.
*/

package org.jwildfire.create.tina.variation;

import org.jwildfire.create.tina.base.Layer;
import org.jwildfire.create.tina.base.XForm;
import org.jwildfire.create.tina.base.XYZPoint;

public class Inversion3DFunc extends VariationFunc implements SupportsGPU {
  private static final long serialVersionUID = 1L;

  private static final String PARAM_SCALE = "scale";
  private static final String PARAM_ROTATION = "rotation";
  private static final String PARAM_TILT_X = "tilt_x";
  private static final String PARAM_TILT_Y = "tilt_y";
  private static final String PARAM_CENTER_X = "center_x";
  private static final String PARAM_CENTER_Y = "center_y";
  private static final String PARAM_CENTER_Z = "center_z";
  private static final String PARAM_SHAPE = "shape";
  private static final String PARAM_SHAPE2 = "shape2";
  private static final String PARAM_MORPH = "morph";
  private static final String PARAM_INVERSION_MODE = "imode";
  private static final String PARAM_HIDE_UNINVERTED = "hide_uninverted";
  private static final String PARAM_A = "a";
  private static final String PARAM_B = "b";
  private static final String PARAM_C = "c";
  private static final String PARAM_D = "d";
  private static final String PARAM_E = "e";
  private static final String PARAM_F = "f";
  private static final String PARAM_M2 = "m2";
  private static final String PARAM_TRUNCATE = "truncate";
  private static final String PARAM_RING_MODE = "ring_mode";
  private static final String PARAM_RING_SCALE = "ring_scale";
  private static final String PARAM_PNORM_POINT = "pnorm_point";
  private static final String PARAM_PNORM_SHAPE = "pnorm_shape";
  private static final String PARAM_PNORM_PMOD = "pnorm_pmod";
  private static final String PARAM_PNORM_SMOD = "pnorm_smod";
  private static final String PARAM_DRAW_SHAPE = "draw_shape";
  private static final String PARAM_SHAPE_THICKNESS = "shape_thickness";
  private static final String PARAM_PASSTHROUGH = "passthrough";
  private static final String PARAM_DIRECT_COLOR_MEASURE = "color_measure";
  private static final String PARAM_DIRECT_COLOR_GRADIENT = "color_gradient";
  private static final String PARAM_COLOR_LOW_THRESH = "color_low_threshold";
  private static final String PARAM_COLOR_HIGH_THRESH = "color_high_threshold";

  private static final String[] ALL_PARAMS = {
      PARAM_SCALE, PARAM_ROTATION, PARAM_TILT_X, PARAM_TILT_Y,
      PARAM_CENTER_X, PARAM_CENTER_Y, PARAM_CENTER_Z,
      PARAM_SHAPE, PARAM_SHAPE2, PARAM_MORPH,
      PARAM_INVERSION_MODE, PARAM_HIDE_UNINVERTED,
      PARAM_A, PARAM_B, PARAM_C, PARAM_D, PARAM_E, PARAM_F, PARAM_M2, PARAM_TRUNCATE,
      PARAM_RING_MODE, PARAM_RING_SCALE,
      PARAM_PNORM_POINT, PARAM_PNORM_SHAPE, PARAM_PNORM_PMOD, PARAM_PNORM_SMOD,
      PARAM_DRAW_SHAPE, PARAM_SHAPE_THICKNESS, PARAM_PASSTHROUGH,
      PARAM_DIRECT_COLOR_MEASURE, PARAM_DIRECT_COLOR_GRADIENT, PARAM_COLOR_LOW_THRESH, PARAM_COLOR_HIGH_THRESH
  };

  // ring modes
  private static final int IGNORE_RING = 0;
  private static final int INVERSION_INSIDE_RING_ONLY = 1;
  private static final int INVERSION_OUTSIDE_RING_ONLY = 2;

  // inversion modes
  private static final int STANDARD = 0;
  private static final int EXTERNAL_INVERSION_ONLY = 1;
  private static final int INTERNAL_INVERSION_ONLY = 2;

  // shapes
  private static final int SPHERE = 0;
  private static final int ELLIPSOID = 1;
  private static final int HYPERBOLOID = 2;
  private static final int POLYHEDRON = 3;
  private static final int RHODONEA = 4;
  private static final int SUPERELLIPSOID = 5;
  private static final int SUPERSHAPE = 6;
  private static final int CYLINDER = 7;
  private static final int SHAPE_COUNT = 8;

  // direct color measures
  private static final int NONE = 0;
  private static final int DST_DISTANCE_FROM_BOUNDARY = 1;
  private static final int SRC_DISTANCE_FROM_BOUNDARY = 2;
  private static final int DST_DISTANCE_FROM_SRC = 3;
  private static final int DST_RADIAL_DIFFERENCE = 4;
  private static final int BOUNDARY_FACET = 5;
  private static final int BOUNDARY_AZIMUTH = 6;
  private static final int LOG_DEPTH = 7;
  private static final int COLOR_MEASURE_COUNT = 8;

  private static final int COLORMAP_CLAMP = 1;
  private static final int COLORMAP_WRAP = 2;

  private static final double TWO_PI = 2.0 * Math.PI;
  private static final double TINY = 1.0e-12;
  private static final double INV_SQRT3 = 1.0 / Math.sqrt(3.0);
  private static final double PHI = (1.0 + Math.sqrt(5.0)) / 2.0;
  private static final double INV_PHI = PHI - 1.0;
  private static final double DODECA_ICOSA_RATIO = Math.sqrt((5.0 + 2.0 * Math.sqrt(5.0)) / 15.0); // inradius / circumradius

  // parameters
  private double scale = 1.0;
  private double rotation_pi_fraction = 0.0;
  private double tilt_x_pi_fraction = 0.0;
  private double tilt_y_pi_fraction = 0.0;
  private double center_x = 0.0;
  private double center_y = 0.0;
  private double center_z = 0.0;
  private int shape_mode = SPHERE;
  private int shape2_mode = SPHERE;
  private double morph = 0.0;
  private int inversion_mode = STANDARD;
  private boolean hide_uninverted = false;
  private double a = 1.0;
  private double b = 1.0;
  private double c = 1.0;
  private double d = 1.0;
  private double e = 1.0;
  private double f = 1.0;
  private double m2 = 0.0;
  private double truncate = 0.0;
  private int ring_mode = IGNORE_RING;
  private double ring_scale = 1.0;
  private double pnorm_point = 2.0;
  private double pnorm_shape = 2.0;
  private double pnorm_pmod = 1.0;
  private double pnorm_smod = 1.0;
  private double draw_shape = 0.0;
  private double shape_thickness = 0.0;
  private double passthrough = 0.0;
  private int direct_color_measure = NONE;
  private int direct_color_gradient = COLORMAP_CLAMP;
  private double color_low_thresh = 0.0;
  private double color_high_thresh = 1.0;

  // derived in init()
  private double m00 = 1, m01 = 0, m02 = 0, m10 = 0, m11 = 1, m12 = 0, m20 = 0, m21 = 0, m22 = 1; // local -> world
  private double ring_rmin = 1.0;
  private double ring_rmax = 1.0;

  // scratch
  private double famBest;
  private int famIdx;
  private double facetVal;            // normalized facet id [0,1) of the last boundary evaluation
  private double lx, ly, lz;          // last local-frame direction
  private double cpx, cpy, cpz;       // last boundary point relative to the center (world frame)

  @Override
  public void init(FlameTransformationContext pContext, Layer pLayer, XForm pXForm, double pAmount) {
    // world = Rz(rotation) * Ry(tilt_y) * Rx(tilt_x) * local
    double az = Math.PI * rotation_pi_fraction;
    double ay = Math.PI * tilt_y_pi_fraction;
    double ax = Math.PI * tilt_x_pi_fraction;
    double cz = Math.cos(az), sz = Math.sin(az);
    double cy = Math.cos(ay), sy = Math.sin(ay);
    double cx = Math.cos(ax), sx = Math.sin(ax);
    m00 = cz * cy;
    m01 = cz * sy * sx - sz * cx;
    m02 = cz * sy * cx + sz * sx;
    m10 = sz * cy;
    m11 = sz * sy * sx + cz * cx;
    m12 = sz * sy * cx - cz * sx;
    m20 = -sy;
    m21 = cy * sx;
    m22 = cy * cx;

    if (ring_scale <= scale) {
      ring_rmin = ring_scale * scale;
      ring_rmax = (scale * scale) / ring_rmin;
    } else {
      ring_rmax = ring_scale * scale;
      ring_rmin = (scale * scale) / ring_rmax;
    }
  }

  // ---------------------------------------------------------------------------------------------
  // polyhedron face-normal families (no arrays, so the same logic runs on the GPU)
  //   A: (+-1,+-1,+-1)/sqrt(3), parity 0 = all 8, 1 = even sign product (4), 2 = odd (4)
  //   B: cyclic permutations of (0, +-u, +-v), normalized (12)
  //   C: +-axes (6)
  // ---------------------------------------------------------------------------------------------

  private void famA(double x, double y, double z, int parity, int offset) {
    int k = 0;
    for (int i = 0; i < 8; i++) {
      double sx = ((i & 1) != 0) ? -1.0 : 1.0;
      double sy = ((i & 2) != 0) ? -1.0 : 1.0;
      double sz = ((i & 4) != 0) ? -1.0 : 1.0;
      double prod = sx * sy * sz;
      if ((parity == 1 && prod < 0) || (parity == 2 && prod > 0)) {
        continue;
      }
      double dp = (sx * x + sy * y + sz * z) * INV_SQRT3;
      if (dp > famBest) {
        famBest = dp;
        famIdx = offset + k;
      }
      k++;
    }
  }

  private void famB(double x, double y, double z, double u, double v, int offset) {
    double inv = 1.0 / Math.sqrt(u * u + v * v);
    int k = 0;
    for (int p = 0; p < 3; p++) {
      for (int i = 0; i < 4; i++) {
        double su = ((i & 1) != 0) ? -u : u;
        double sv = ((i & 2) != 0) ? -v : v;
        double dp;
        if (p == 0) {
          dp = su * y + sv * z;
        } else if (p == 1) {
          dp = su * z + sv * x;
        } else {
          dp = su * x + sv * y;
        }
        dp *= inv;
        if (dp > famBest) {
          famBest = dp;
          famIdx = offset + k;
        }
        k++;
      }
    }
  }

  private void famC(double x, double y, double z, int offset) {
    if (x > famBest) { famBest = x; famIdx = offset; }
    if (-x > famBest) { famBest = -x; famIdx = offset + 1; }
    if (y > famBest) { famBest = y; famIdx = offset + 2; }
    if (-y > famBest) { famBest = -y; famIdx = offset + 3; }
    if (z > famBest) { famBest = z; famIdx = offset + 4; }
    if (-z > famBest) { famBest = -z; famIdx = offset + 5; }
  }

  private static int polyType(double faces) {
    int n = (int) Math.floor(faces);
    if (n < 5) return 0;  // tetrahedron
    if (n < 7) return 1;  // cube
    if (n < 10) return 2; // octahedron
    if (n < 16) return 3; // dodecahedron
    return 4;             // icosahedron
  }

  /** max over primal face normals; returns face count */
  private int polyPrimal(int type, double x, double y, double z) {
    famBest = -2.0;
    famIdx = 0;
    switch (type) {
      case 0: famA(x, y, z, 1, 0); return 4;
      case 1: famC(x, y, z, 0); return 6;
      case 2: famA(x, y, z, 0, 0); return 8;
      case 3: famB(x, y, z, 1.0, PHI, 0); return 12;
      default: famA(x, y, z, 0, 0); famB(x, y, z, PHI, INV_PHI, 8); return 20;
    }
  }

  /** max over vertex directions (= dual face normals); returns vertex count */
  private int polyDual(int type, double x, double y, double z) {
    famBest = -2.0;
    famIdx = 0;
    switch (type) {
      case 0: famA(x, y, z, 2, 0); return 4;
      case 1: famA(x, y, z, 0, 0); return 8;
      case 2: famC(x, y, z, 0); return 6;
      case 3: famA(x, y, z, 0, 0); famB(x, y, z, PHI, INV_PHI, 8); return 20;
      default: famB(x, y, z, 1.0, PHI, 0); return 12;
    }
  }

  private static double gielis(double t, double m, double aa, double bb, double n1, double n2, double n3) {
    double ca = Math.abs(Math.cos(m * t / 4.0) / aa);
    double sb = Math.abs(Math.sin(m * t / 4.0) / bb);
    double s = Math.pow(ca, n2) + Math.pow(sb, n3);
    if (!(s > TINY)) {
      return 0.0;
    }
    return Math.pow(s, -1.0 / n1);
  }

  private static long gcd(long p, long q) {
    while (q != 0) {
      long t = p % q;
      p = q;
      q = t;
    }
    return p;
  }

  /**
   * Distance from the center to the boundary surface along the unit direction (x,y,z), given in the
   * shape's local frame. Returns a negative value if the ray does not meet the surface.
   * Sets facetVal.
   */
  private double boundaryRadius(int shp, double x, double y, double z) {
    facetVal = (((x < 0) ? 1 : 0) + ((y < 0) ? 2 : 0) + ((z < 0) ? 4 : 0)) / 8.0;
    switch (shp) {
      case ELLIPSOID: {
        double den = (x * x) / (a * a) + (y * y) / (b * b) + (z * z) / (c * c);
        if (!(den > TINY)) return -1.0;
        return scale / Math.sqrt(den);
      }
      case HYPERBOLOID: {
        double den = (x * x) / (a * a) + (y * y) / (b * b) - (z * z) / (c * c);
        if (!(den > TINY)) return -1.0;
        return scale / Math.sqrt(den);
      }
      case POLYHEDRON: {
        int type = polyType(a);
        double ratio = (type == 0) ? 1.0 / 3.0 : ((type <= 2) ? INV_SQRT3 : DODECA_ICOSA_RATIO);
        int nf = polyPrimal(type, x, y, z);
        double mp = famBest;
        int ip = famIdx;
        if (!(mp > TINY)) return -1.0;
        double r = scale * ratio / mp;
        int count = nf;
        int idx = ip;
        if (truncate != 0.0) {
          double cosAlpha = (type == 0) ? -1.0 / 3.0 : (type == 1) ? 1.0 / 3.0 : (type == 2) ? 0.0 : (type == 3) ? Math.sqrt(5.0) / 3.0 : 1.0 / Math.sqrt(5.0);
          double h = 1.0 - truncate * (1.0 - cosAlpha) / 2.0;
          if (h < 0.02) h = 0.02;
          int nv = polyDual(type, x, y, z);
          count = nf + nv;
          if (famBest > TINY) {
            double rd = scale * h / famBest;
            if (rd < r) {
              r = rd;
              idx = nf + famIdx;
            }
          }
        }
        facetVal = idx / (double) count;
        return r;
      }
      case RHODONEA: {
        double k = (Math.abs(b) > TINY) ? a / b : a;
        int branches = 1;
        if (a == Math.floor(a) && b == Math.floor(b) && b != 0 && k != Math.floor(k)) {
          long kn = Math.abs((long) a);
          long kd = Math.abs((long) b);
          long g = gcd(kn, kd);
          if (g > 1) kd = kd / g;
          if (kd > 64) kd = 64;
          branches = (int) kd;
        }
        double theta = Math.atan2(y, x);
        double lat = Math.asin(Math.max(-1.0, Math.min(1.0, z)));
        double latf = Math.cos(d * lat);
        // a rose point with negative r at angle t lies in direction t+pi: check direct and
        // antipodal branches over all turns until the curve closes
        double best = -1.0;
        int bestJ = 0;
        int steps = 2 * branches;
        for (int j = 0; j < steps; j++) {
          double r = Math.cos(k * (theta + j * Math.PI)) * latf + c;
          if ((j & 1) == 1) r = -r;
          if (r > best) {
            best = r;
            bestJ = j;
          }
        }
        facetVal = bestJ / (double) steps;
        if (!(best > TINY)) return -1.0;
        return scale * best;
      }
      case SUPERELLIPSOID: {
        double e2 = Math.max(Math.abs(d), 1.0e-3); // east-west (horizontal) squareness
        double e1 = Math.max(Math.abs(e), 1.0e-3); // north-south (vertical) squareness
        double qx = Math.abs(x / a), qy = Math.abs(y / b), qz = Math.abs(z / c);
        // homogeneous of degree 2/e1: normalise by the largest component to avoid underflow
        double m = Math.max(qx, Math.max(qy, qz));
        if (!(m > 0.0) || Double.isInfinite(m)) return -1.0;
        qx /= m;
        qy /= m;
        qz /= m;
        double F = Math.pow(Math.pow(qx, 2.0 / e2) + Math.pow(qy, 2.0 / e2), e2 / e1) + Math.pow(qz, 2.0 / e1);
        if (!(F > 0.0)) return -1.0;
        return scale / m * Math.pow(F, -e1 / 2.0);
      }
      case SUPERSHAPE: {
        double theta = Math.atan2(y, x);
        double lat = Math.asin(Math.max(-1.0, Math.min(1.0, z)));
        double r = gielis(theta, c, a, b, d, e, f) * gielis(lat, m2, a, b, d, e, f);
        if (!(r > TINY) || Double.isInfinite(r)) return -1.0;
        return scale * r;
      }
      case CYLINDER: {
        double rho = Math.sqrt(x * x + y * y);
        double tSide = (rho > TINY) ? 1.0 / rho : 1.0e30;
        double tCap = (Math.abs(z) > TINY) ? Math.abs(a) / Math.abs(z) : 1.0e30;
        double t = Math.min(tSide, tCap);
        facetVal = (tSide <= tCap) ? 0.0 : ((z > 0) ? 1.0 / 3.0 : 2.0 / 3.0);
        if (!(t > TINY) || t >= 1.0e30) return -1.0;
        return scale * t;
      }
      case SPHERE:
      default:
        return scale;
    }
  }

  /**
   * Boundary radius along the world-space unit direction (ux,uy,uz), including the shape morph.
   * Sets lx/ly/lz, cpx/cpy/cpz (relative to center) and facetVal. Negative = no intersection.
   */
  private double boundaryPoint(double ux, double uy, double uz) {
    lx = m00 * ux + m10 * uy + m20 * uz;
    ly = m01 * ux + m11 * uy + m21 * uz;
    lz = m02 * ux + m12 * uy + m22 * uz;
    double r = boundaryRadius(shape_mode, lx, ly, lz);
    if (morph != 0.0 && r > 0) {
      double fv = facetVal;
      double r2 = boundaryRadius(shape2_mode, lx, ly, lz);
      facetVal = fv;
      r = (r2 > 0) ? (1.0 - morph) * r + morph * r2 : -1.0;
    }
    if (Double.isNaN(r)) r = -1.0;
    cpx = r * ux;
    cpy = r * uy;
    cpz = r * uz;
    return r;
  }

  @Override
  public void transform(FlameTransformationContext pContext, XForm pXForm, XYZPoint pAffineTP, XYZPoint pVarTP, double pAmount) {
    double xin = pAffineTP.x;
    double yin = pAffineTP.y;
    double zin = pAffineTP.z;

    if (draw_shape > 0 && pContext.random() < draw_shape) {
      for (int tries = 0; tries < 8; tries++) {
        double uz = 2.0 * pContext.random() - 1.0;
        double ph = TWO_PI * pContext.random();
        double rr = Math.sqrt(Math.max(0.0, 1.0 - uz * uz));
        double r = boundaryPoint(rr * Math.cos(ph), rr * Math.sin(ph), uz);
        if (r > 0) {
          pVarTP.x += center_x + cpx;
          pVarTP.y += center_y + cpy;
          pVarTP.z += center_z + cpz;
          if (shape_thickness != 0) {
            pVarTP.x += 0.01 * (pContext.random() - 0.5) * shape_thickness;
            pVarTP.y += 0.01 * (pContext.random() - 0.5) * shape_thickness;
            pVarTP.z += 0.01 * (pContext.random() - 0.5) * shape_thickness;
          }
          break;
        }
      }
      return;
    }

    if (passthrough > 0 && pContext.random() < passthrough) {
      pVarTP.x += xin;
      pVarTP.y += yin;
      pVarTP.z += zin;
      return;
    }

    double qx = xin - center_x;
    double qy = yin - center_y;
    double qz = zin - center_z;
    double rin = Math.sqrt(qx * qx + qy * qy + qz * qz);
    boolean do_inversion = false;
    double rcurve = -1.0;

    if (rin > TINY) {
      rcurve = boundaryPoint(qx / rin, qy / rin, qz / rin);
      if (rcurve > 0) {
        if (inversion_mode == EXTERNAL_INVERSION_ONLY) {
          do_inversion = rin > rcurve;
        } else if (inversion_mode == INTERNAL_INVERSION_ONLY) {
          do_inversion = rin < rcurve;
        } else {
          do_inversion = true;
        }
        if (do_inversion && ring_mode != IGNORE_RING && ring_scale != 1) {
          if (ring_mode == INVERSION_INSIDE_RING_ONLY) {
            do_inversion = (rin >= ring_rmin) && (rin <= ring_rmax);
          } else if (ring_mode == INVERSION_OUTSIDE_RING_ONLY) {
            do_inversion = (rin <= ring_rmin) || (rin >= ring_rmax);
          }
        }
      }
    }

    if (do_inversion) {
      double num_scale;
      double denom_scale;
      if (pnorm_shape == 2 && pnorm_smod == 1) {
        num_scale = rcurve * rcurve;
      } else {
        num_scale = Math.pow(Math.pow(Math.abs(cpx), pnorm_shape) + Math.pow(Math.abs(cpy), pnorm_shape) + Math.pow(Math.abs(cpz), pnorm_shape),
            2.0 / (pnorm_shape * pnorm_smod));
      }
      if (pnorm_point == 2 && pnorm_pmod == 1) {
        denom_scale = rin * rin;
      } else {
        denom_scale = Math.pow(Math.pow(Math.abs(qx), pnorm_point) + Math.pow(Math.abs(qy), pnorm_point) + Math.pow(Math.abs(qz), pnorm_point),
            2.0 / (pnorm_point * pnorm_pmod));
      }
      if (!(denom_scale > TINY)) denom_scale = TINY;
      double iscale = num_scale / denom_scale;
      pVarTP.x += pAmount * (center_x + iscale * qx);
      pVarTP.y += pAmount * (center_y + iscale * qy);
      pVarTP.z += pAmount * (center_z + iscale * qz);
      pVarTP.doHide = false;
      if (direct_color_measure != NONE) {
        setColor(pAffineTP, pVarTP, iscale, rin, rcurve);
      }
    } else {
      pVarTP.x += xin;
      pVarTP.y += yin;
      pVarTP.z += zin;
      pVarTP.doHide = hide_uninverted;
    }
  }

  private void setColor(XYZPoint srcPoint, XYZPoint dstPoint, double iscale, double rin, double rcurve) {
    double val;
    double bx = center_x + cpx, by = center_y + cpy, bz = center_z + cpz;
    switch (direct_color_measure) {
      case DST_DISTANCE_FROM_BOUNDARY: {
        double dx = dstPoint.x - bx, dy = dstPoint.y - by, dz = dstPoint.z - bz;
        val = Math.sqrt(dx * dx + dy * dy + dz * dz);
        break;
      }
      case SRC_DISTANCE_FROM_BOUNDARY: {
        double dx = srcPoint.x - bx, dy = srcPoint.y - by, dz = srcPoint.z - bz;
        val = Math.sqrt(dx * dx + dy * dy + dz * dz);
        break;
      }
      case DST_DISTANCE_FROM_SRC: {
        double dx = dstPoint.x - srcPoint.x, dy = dstPoint.y - srcPoint.y, dz = dstPoint.z - srcPoint.z;
        val = Math.sqrt(dx * dx + dy * dy + dz * dz);
        break;
      }
      case DST_RADIAL_DIFFERENCE: {
        double sphere = scale * scale / (rin * rin);
        val = (Math.abs(sphere) > TINY) ? iscale / sphere : 0.0;
        break;
      }
      case BOUNDARY_FACET:
        val = facetVal;
        break;
      case BOUNDARY_AZIMUTH:
        val = (Math.atan2(ly, lx) + Math.PI) / TWO_PI;
        break;
      case LOG_DEPTH:
        val = Math.log(rin / rcurve);
        break;
      default:
        return;
    }
    dstPoint.rgbColor = false;
    dstPoint.color = mapColor(val);
  }

  private double mapColor(double val) {
    double low = color_low_thresh;
    double high = color_high_thresh;
    if (low > high) {
      double t = low;
      low = high;
      high = t;
    }
    double range = high - low;
    double col;
    if (range <= TINY) {
      col = (val < low) ? 0.0 : 1.0;
    } else if (direct_color_gradient == COLORMAP_WRAP) {
      double v = (val - low) / range;
      col = v - Math.floor(v);
    } else {
      col = (val - low) / range;
    }
    if (!(col >= 0.0)) col = 0.0;
    if (col > 1.0) col = 1.0;
    return col;
  }

  // ---------------------------------------------------------------------------------------------
  // GPU (FARender)
  // ---------------------------------------------------------------------------------------------

  @Override
  public String getGPUFunctions(FlameTransformationContext context) {
    return ""
        + "__device__ void inversion3D_famA(float x, float y, float z, int parity, int offset, float *best, int *idx) {\n"
        + "  int k = 0;\n"
        + "  for (int i = 0; i < 8; i++) {\n"
        + "    float sx = ((i & 1) != 0) ? -1.f : 1.f;\n"
        + "    float sy = ((i & 2) != 0) ? -1.f : 1.f;\n"
        + "    float sz = ((i & 4) != 0) ? -1.f : 1.f;\n"
        + "    float prod = sx * sy * sz;\n"
        + "    if ((parity == 1 && prod < 0.f) || (parity == 2 && prod > 0.f)) continue;\n"
        + "    float dp = (sx * x + sy * y + sz * z) * 0.57735026919f;\n"
        + "    if (dp > *best) { *best = dp; *idx = offset + k; }\n"
        + "    k++;\n"
        + "  }\n"
        + "}\n"
        + "__device__ void inversion3D_famB(float x, float y, float z, float u, float v, int offset, float *best, int *idx) {\n"
        + "  float inv = 1.f / sqrtf(u * u + v * v);\n"
        + "  int k = 0;\n"
        + "  for (int p = 0; p < 3; p++) {\n"
        + "    for (int i = 0; i < 4; i++) {\n"
        + "      float su = ((i & 1) != 0) ? -u : u;\n"
        + "      float sv = ((i & 2) != 0) ? -v : v;\n"
        + "      float dp;\n"
        + "      if (p == 0) dp = su * y + sv * z;\n"
        + "      else if (p == 1) dp = su * z + sv * x;\n"
        + "      else dp = su * x + sv * y;\n"
        + "      dp *= inv;\n"
        + "      if (dp > *best) { *best = dp; *idx = offset + k; }\n"
        + "      k++;\n"
        + "    }\n"
        + "  }\n"
        + "}\n"
        + "__device__ void inversion3D_famC(float x, float y, float z, int offset, float *best, int *idx) {\n"
        + "  if (x > *best) { *best = x; *idx = offset; }\n"
        + "  if (-x > *best) { *best = -x; *idx = offset + 1; }\n"
        + "  if (y > *best) { *best = y; *idx = offset + 2; }\n"
        + "  if (-y > *best) { *best = -y; *idx = offset + 3; }\n"
        + "  if (z > *best) { *best = z; *idx = offset + 4; }\n"
        + "  if (-z > *best) { *best = -z; *idx = offset + 5; }\n"
        + "}\n"
        + "__device__ float inversion3D_gielis(float t, float m, float aa, float bb, float n1, float n2, float n3) {\n"
        + "  float ca = fabsf(cosf(m * t / 4.f) / aa);\n"
        + "  float sb = fabsf(sinf(m * t / 4.f) / bb);\n"
        + "  float s = powf(ca, n2) + powf(sb, n3);\n"
        + "  if (!(s > 1.0e-12f)) return 0.f;\n"
        + "  return powf(s, -1.f / n1);\n"
        + "}\n"
        + "__device__ float inversion3D_radius(int shp, float x, float y, float z, float s, float a, float b, float c,\n"
        + "    float d, float e, float f, float m2, float trunc, float *facet) {\n"
        + "  *facet = (((x < 0.f) ? 1.f : 0.f) + ((y < 0.f) ? 2.f : 0.f) + ((z < 0.f) ? 4.f : 0.f)) / 8.f;\n"
        + "  if (shp == 1 || shp == 2) {\n"
        + "    float den = (x * x) / (a * a) + (y * y) / (b * b) + ((shp == 1) ? 1.f : -1.f) * (z * z) / (c * c);\n"
        + "    if (!(den > 1.0e-12f)) return -1.f;\n"
        + "    return s / sqrtf(den);\n"
        + "  } else if (shp == 3) {\n"
        + "    int n = (int) floorf(a);\n"
        + "    int type = (n < 5) ? 0 : (n < 7) ? 1 : (n < 10) ? 2 : (n < 16) ? 3 : 4;\n"
        + "    float ratio = (type == 0) ? (1.f / 3.f) : ((type <= 2) ? 0.57735026919f : 0.79465447229f);\n"
        + "    float best = -2.f; int idx = 0; int nf;\n"
        + "    if (type == 0) { inversion3D_famA(x, y, z, 1, 0, &best, &idx); nf = 4; }\n"
        + "    else if (type == 1) { inversion3D_famC(x, y, z, 0, &best, &idx); nf = 6; }\n"
        + "    else if (type == 2) { inversion3D_famA(x, y, z, 0, 0, &best, &idx); nf = 8; }\n"
        + "    else if (type == 3) { inversion3D_famB(x, y, z, 1.f, 1.61803398875f, 0, &best, &idx); nf = 12; }\n"
        + "    else { inversion3D_famA(x, y, z, 0, 0, &best, &idx); inversion3D_famB(x, y, z, 1.61803398875f, 0.61803398875f, 8, &best, &idx); nf = 20; }\n"
        + "    if (!(best > 1.0e-12f)) return -1.f;\n"
        + "    float r = s * ratio / best;\n"
        + "    int count = nf;\n"
        + "    int fid = idx;\n"
        + "    if (trunc != 0.f) {\n"
        + "      float cosAlpha = (type == 0) ? (-1.f / 3.f) : (type == 1) ? (1.f / 3.f) : (type == 2) ? 0.f : (type == 3) ? 0.74535599250f : 0.44721359550f;\n"
        + "      float h = 1.f - trunc * (1.f - cosAlpha) / 2.f;\n"
        + "      if (h < 0.02f) h = 0.02f;\n"
        + "      float dbest = -2.f; int didx = 0; int nv;\n"
        + "      if (type == 0) { inversion3D_famA(x, y, z, 2, 0, &dbest, &didx); nv = 4; }\n"
        + "      else if (type == 1) { inversion3D_famA(x, y, z, 0, 0, &dbest, &didx); nv = 8; }\n"
        + "      else if (type == 2) { inversion3D_famC(x, y, z, 0, &dbest, &didx); nv = 6; }\n"
        + "      else if (type == 3) { inversion3D_famA(x, y, z, 0, 0, &dbest, &didx); inversion3D_famB(x, y, z, 1.61803398875f, 0.61803398875f, 8, &dbest, &didx); nv = 20; }\n"
        + "      else { inversion3D_famB(x, y, z, 1.f, 1.61803398875f, 0, &dbest, &didx); nv = 12; }\n"
        + "      count = nf + nv;\n"
        + "      if (dbest > 1.0e-12f) {\n"
        + "        float rd = s * h / dbest;\n"
        + "        if (rd < r) { r = rd; fid = nf + didx; }\n"
        + "      }\n"
        + "    }\n"
        + "    *facet = (float) fid / (float) count;\n"
        + "    return r;\n"
        + "  } else if (shp == 4) {\n"
        + "    float k = (fabsf(b) > 1.0e-12f) ? a / b : a;\n"
        + "    int branches = 1;\n"
        + "    if (a == floorf(a) && b == floorf(b) && b != 0.f && k != floorf(k)) {\n"
        + "      int kn = abs((int) a);\n"
        + "      int kd = abs((int) b);\n"
        + "      int p = kn, q = kd;\n"
        + "      while (q != 0) { int t = p % q; p = q; q = t; }\n"
        + "      if (p > 1) kd = kd / p;\n"
        + "      if (kd > 64) kd = 64;\n"
        + "      branches = kd;\n"
        + "    }\n"
        + "    float theta = atan2f(y, x);\n"
        + "    float lat = asinf(fmaxf(-1.f, fminf(1.f, z)));\n"
        + "    float latf = cosf(d * lat);\n"
        + "    float best = -1.f; int bestJ = 0;\n"
        + "    int steps = 2 * branches;\n"
        + "    for (int j = 0; j < steps; j++) {\n"
        + "      float r = cosf(k * (theta + (float) j * 3.14159265359f)) * latf + c;\n"
        + "      if ((j & 1) == 1) r = -r;\n"
        + "      if (r > best) { best = r; bestJ = j; }\n"
        + "    }\n"
        + "    *facet = (float) bestJ / (float) steps;\n"
        + "    if (!(best > 1.0e-12f)) return -1.f;\n"
        + "    return s * best;\n"
        + "  } else if (shp == 5) {\n"
        + "    float e2 = fmaxf(fabsf(d), 1.0e-3f);\n"
        + "    float e1 = fmaxf(fabsf(e), 1.0e-3f);\n"
        + "    float qx = fabsf(x / a), qy = fabsf(y / b), qz = fabsf(z / c);\n"
        + "    float m = fmaxf(qx, fmaxf(qy, qz));\n"
        + "    if (!(m > 0.f) || isinf(m)) return -1.f;\n"
        + "    qx /= m; qy /= m; qz /= m;\n"
        + "    float F = powf(powf(qx, 2.f / e2) + powf(qy, 2.f / e2), e2 / e1) + powf(qz, 2.f / e1);\n"
        + "    if (!(F > 0.f)) return -1.f;\n"
        + "    return s / m * powf(F, -e1 / 2.f);\n"
        + "  } else if (shp == 6) {\n"
        + "    float theta = atan2f(y, x);\n"
        + "    float lat = asinf(fmaxf(-1.f, fminf(1.f, z)));\n"
        + "    float r = inversion3D_gielis(theta, c, a, b, d, e, f) * inversion3D_gielis(lat, m2, a, b, d, e, f);\n"
        + "    if (!(r > 1.0e-12f) || isinf(r)) return -1.f;\n"
        + "    return s * r;\n"
        + "  } else if (shp == 7) {\n"
        + "    float rho = sqrtf(x * x + y * y);\n"
        + "    float tSide = (rho > 1.0e-12f) ? 1.f / rho : 1.0e30f;\n"
        + "    float tCap = (fabsf(z) > 1.0e-12f) ? fabsf(a) / fabsf(z) : 1.0e30f;\n"
        + "    float t = fminf(tSide, tCap);\n"
        + "    *facet = (tSide <= tCap) ? 0.f : ((z > 0.f) ? (1.f / 3.f) : (2.f / 3.f));\n"
        + "    if (!(t > 1.0e-12f) || t >= 1.0e30f) return -1.f;\n"
        + "    return s * t;\n"
        + "  }\n"
        + "  return s;\n"
        + "}\n"
        + "__device__ float inversion3D_boundary(float ux, float uy, float uz,\n"
        + "    float m00, float m01, float m02, float m10, float m11, float m12, float m20, float m21, float m22,\n"
        + "    int shp, int shp2, float morph, float s, float a, float b, float c, float d, float e, float f,\n"
        + "    float m2, float trunc, float *facet, float *lx, float *ly, float *lz) {\n"
        + "  *lx = m00 * ux + m10 * uy + m20 * uz;\n"
        + "  *ly = m01 * ux + m11 * uy + m21 * uz;\n"
        + "  *lz = m02 * ux + m12 * uy + m22 * uz;\n"
        + "  float r = inversion3D_radius(shp, *lx, *ly, *lz, s, a, b, c, d, e, f, m2, trunc, facet);\n"
        + "  if (morph != 0.f && r > 0.f) {\n"
        + "    float fv2;\n"
        + "    float r2 = inversion3D_radius(shp2, *lx, *ly, *lz, s, a, b, c, d, e, f, m2, trunc, &fv2);\n"
        + "    r = (r2 > 0.f) ? (1.f - morph) * r + morph * r2 : -1.f;\n"
        + "  }\n"
        + "  if (isnan(r)) r = -1.f;\n"
        + "  return r;\n"
        + "}\n";
  }

  @Override
  public String getGPUCode(FlameTransformationContext context) {
    return gpuHiddenDecls() + gpuBody();
  }

  /**
   * FARender only declares the parameters returned by getParameterNames(), so the GPU code declares the
   * currently hidden ones itself (with their values; hidden parameters have no effect).
   */
  private String gpuHiddenDecls() {
    StringBuilder sb = new StringBuilder();
    Object[] vals = allParameterValues();
    for (int i = 0; i < ALL_PARAMS.length; i++) {
      if (!isVisible(ALL_PARAMS[i])) {
        double v = ((Number) vals[i]).doubleValue();
        if (Double.isNaN(v) || Double.isInfinite(v)) v = 0.0;
        sb.append("float __inversion3D_").append(ALL_PARAMS[i]).append(" = ").append(Double.toString(v)).append("f;\n");
      }
    }
    return sb.toString();
  }

  private String gpuBody() {
    return ""
        + "float inv3_amt = __inversion3D;\n"
        + "float inv3_s = __inversion3D_scale;\n"
        + "float inv3_az = 3.14159265359f * __inversion3D_rotation;\n"
        + "float inv3_ay = 3.14159265359f * __inversion3D_tilt_y;\n"
        + "float inv3_ax = 3.14159265359f * __inversion3D_tilt_x;\n"
        + "float inv3_cz = cosf(inv3_az), inv3_sz = sinf(inv3_az);\n"
        + "float inv3_cy = cosf(inv3_ay), inv3_sy = sinf(inv3_ay);\n"
        + "float inv3_cx = cosf(inv3_ax), inv3_sx = sinf(inv3_ax);\n"
        + "float inv3_m00 = inv3_cz * inv3_cy;\n"
        + "float inv3_m01 = inv3_cz * inv3_sy * inv3_sx - inv3_sz * inv3_cx;\n"
        + "float inv3_m02 = inv3_cz * inv3_sy * inv3_cx + inv3_sz * inv3_sx;\n"
        + "float inv3_m10 = inv3_sz * inv3_cy;\n"
        + "float inv3_m11 = inv3_sz * inv3_sy * inv3_sx + inv3_cz * inv3_cx;\n"
        + "float inv3_m12 = inv3_sz * inv3_sy * inv3_cx - inv3_cz * inv3_sx;\n"
        + "float inv3_m20 = -inv3_sy;\n"
        + "float inv3_m21 = inv3_cy * inv3_sx;\n"
        + "float inv3_m22 = inv3_cy * inv3_cx;\n"
        + "int inv3_shape = (int) __inversion3D_shape;\n"
        + "int inv3_shape2 = (int) __inversion3D_shape2;\n"
        + "float inv3_ccx = __inversion3D_center_x, inv3_ccy = __inversion3D_center_y, inv3_ccz = __inversion3D_center_z;\n"
        + "float inv3_facet = 0.f, inv3_lx = 0.f, inv3_ly = 0.f, inv3_lz = 0.f;\n"
        + "if (__inversion3D_draw_shape > 0.f && RANDFLOAT() < __inversion3D_draw_shape) {\n"
        + "  for (int inv3_t = 0; inv3_t < 8; inv3_t++) {\n"
        + "    float inv3_uz = 2.f * RANDFLOAT() - 1.f;\n"
        + "    float inv3_ph = 6.28318530718f * RANDFLOAT();\n"
        + "    float inv3_rr = sqrtf(fmaxf(0.f, 1.f - inv3_uz * inv3_uz));\n"
        + "    float inv3_ux = inv3_rr * cosf(inv3_ph), inv3_uy = inv3_rr * sinf(inv3_ph);\n"
        + "    float inv3_r = inversion3D_boundary(inv3_ux, inv3_uy, inv3_uz,\n"
        + "        inv3_m00, inv3_m01, inv3_m02, inv3_m10, inv3_m11, inv3_m12, inv3_m20, inv3_m21, inv3_m22,\n"
        + "        inv3_shape, inv3_shape2, __inversion3D_morph, inv3_s, __inversion3D_a, __inversion3D_b, __inversion3D_c,\n"
        + "        __inversion3D_d, __inversion3D_e, __inversion3D_f, __inversion3D_m2, __inversion3D_truncate,\n"
        + "        &inv3_facet, &inv3_lx, &inv3_ly, &inv3_lz);\n"
        + "    if (inv3_r > 0.f) {\n"
        + "      __px += inv3_ccx + inv3_r * inv3_ux;\n"
        + "      __py += inv3_ccy + inv3_r * inv3_uy;\n"
        + "      __pz += inv3_ccz + inv3_r * inv3_uz;\n"
        + "      if (__inversion3D_shape_thickness != 0.f) {\n"
        + "        __px += 0.01f * (RANDFLOAT() - 0.5f) * __inversion3D_shape_thickness;\n"
        + "        __py += 0.01f * (RANDFLOAT() - 0.5f) * __inversion3D_shape_thickness;\n"
        + "        __pz += 0.01f * (RANDFLOAT() - 0.5f) * __inversion3D_shape_thickness;\n"
        + "      }\n"
        + "      break;\n"
        + "    }\n"
        + "  }\n"
        + "} else if (__inversion3D_passthrough > 0.f && RANDFLOAT() < __inversion3D_passthrough) {\n"
        + "  __px += __x;\n"
        + "  __py += __y;\n"
        + "  __pz += __z;\n"
        + "} else {\n"
        + "  float inv3_qx = __x - inv3_ccx, inv3_qy = __y - inv3_ccy, inv3_qz = __z - inv3_ccz;\n"
        + "  float inv3_rin = sqrtf(inv3_qx * inv3_qx + inv3_qy * inv3_qy + inv3_qz * inv3_qz);\n"
        + "  int inv3_do = 0;\n"
        + "  float inv3_rc = -1.f;\n"
        + "  float inv3_ux = 0.f, inv3_uy = 0.f, inv3_uz = 0.f;\n"
        + "  if (inv3_rin > 1.0e-12f) {\n"
        + "    inv3_ux = inv3_qx / inv3_rin; inv3_uy = inv3_qy / inv3_rin; inv3_uz = inv3_qz / inv3_rin;\n"
        + "    inv3_rc = inversion3D_boundary(inv3_ux, inv3_uy, inv3_uz,\n"
        + "        inv3_m00, inv3_m01, inv3_m02, inv3_m10, inv3_m11, inv3_m12, inv3_m20, inv3_m21, inv3_m22,\n"
        + "        inv3_shape, inv3_shape2, __inversion3D_morph, inv3_s, __inversion3D_a, __inversion3D_b, __inversion3D_c,\n"
        + "        __inversion3D_d, __inversion3D_e, __inversion3D_f, __inversion3D_m2, __inversion3D_truncate,\n"
        + "        &inv3_facet, &inv3_lx, &inv3_ly, &inv3_lz);\n"
        + "    if (inv3_rc > 0.f) {\n"
        + "      int inv3_imode = (int) __inversion3D_imode;\n"
        + "      if (inv3_imode == 1) inv3_do = inv3_rin > inv3_rc;\n"
        + "      else if (inv3_imode == 2) inv3_do = inv3_rin < inv3_rc;\n"
        + "      else inv3_do = 1;\n"
        + "      int inv3_ringmode = (int) __inversion3D_ring_mode;\n"
        + "      float inv3_rs = __inversion3D_ring_scale;\n"
        + "      if (inv3_do && inv3_ringmode != 0 && inv3_rs != 1.f) {\n"
        + "        float inv3_rmin, inv3_rmax;\n"
        + "        if (inv3_rs <= inv3_s) { inv3_rmin = inv3_rs * inv3_s; inv3_rmax = (inv3_s * inv3_s) / inv3_rmin; }\n"
        + "        else { inv3_rmax = inv3_rs * inv3_s; inv3_rmin = (inv3_s * inv3_s) / inv3_rmax; }\n"
        + "        if (inv3_ringmode == 1) inv3_do = (inv3_rin >= inv3_rmin) && (inv3_rin <= inv3_rmax);\n"
        + "        else if (inv3_ringmode == 2) inv3_do = (inv3_rin <= inv3_rmin) || (inv3_rin >= inv3_rmax);\n"
        + "      }\n"
        + "    }\n"
        + "  }\n"
        + "  if (inv3_do) {\n"
        + "    float inv3_cpx = inv3_rc * inv3_ux, inv3_cpy = inv3_rc * inv3_uy, inv3_cpz = inv3_rc * inv3_uz;\n"
        + "    float inv3_ps = __inversion3D_pnorm_shape, inv3_pp = __inversion3D_pnorm_point;\n"
        + "    float inv3_num, inv3_den;\n"
        + "    if (inv3_ps == 2.f && __inversion3D_pnorm_smod == 1.f) inv3_num = inv3_rc * inv3_rc;\n"
        + "    else inv3_num = powf(powf(fabsf(inv3_cpx), inv3_ps) + powf(fabsf(inv3_cpy), inv3_ps) + powf(fabsf(inv3_cpz), inv3_ps),\n"
        + "        2.f / (inv3_ps * __inversion3D_pnorm_smod));\n"
        + "    if (inv3_pp == 2.f && __inversion3D_pnorm_pmod == 1.f) inv3_den = inv3_rin * inv3_rin;\n"
        + "    else inv3_den = powf(powf(fabsf(inv3_qx), inv3_pp) + powf(fabsf(inv3_qy), inv3_pp) + powf(fabsf(inv3_qz), inv3_pp),\n"
        + "        2.f / (inv3_pp * __inversion3D_pnorm_pmod));\n"
        + "    if (!(inv3_den > 1.0e-12f)) inv3_den = 1.0e-12f;\n"
        + "    float inv3_is = inv3_num / inv3_den;\n"
        + "    __px += inv3_amt * (inv3_ccx + inv3_is * inv3_qx);\n"
        + "    __py += inv3_amt * (inv3_ccy + inv3_is * inv3_qy);\n"
        + "    __pz += inv3_amt * (inv3_ccz + inv3_is * inv3_qz);\n"
        + "    __doHide = false;\n"
        + "    int inv3_cm = (int) __inversion3D_color_measure;\n"
        + "    if (inv3_cm > 0 && inv3_cm < 8) {\n"
        + "      float inv3_v = 0.f;\n"
        + "      float inv3_bx = inv3_ccx + inv3_cpx, inv3_by = inv3_ccy + inv3_cpy, inv3_bz = inv3_ccz + inv3_cpz;\n"
        + "      if (inv3_cm == 1) inv3_v = sqrtf((__px - inv3_bx) * (__px - inv3_bx) + (__py - inv3_by) * (__py - inv3_by) + (__pz - inv3_bz) * (__pz - inv3_bz));\n"
        + "      else if (inv3_cm == 2) inv3_v = sqrtf((__x - inv3_bx) * (__x - inv3_bx) + (__y - inv3_by) * (__y - inv3_by) + (__z - inv3_bz) * (__z - inv3_bz));\n"
        + "      else if (inv3_cm == 3) inv3_v = sqrtf((__px - __x) * (__px - __x) + (__py - __y) * (__py - __y) + (__pz - __z) * (__pz - __z));\n"
        + "      else if (inv3_cm == 4) { float inv3_sph = inv3_s * inv3_s / (inv3_rin * inv3_rin); inv3_v = (fabsf(inv3_sph) > 1.0e-12f) ? inv3_is / inv3_sph : 0.f; }\n"
        + "      else if (inv3_cm == 5) inv3_v = inv3_facet;\n"
        + "      else if (inv3_cm == 6) inv3_v = (atan2f(inv3_ly, inv3_lx) + 3.14159265359f) / 6.28318530718f;\n"
        + "      else inv3_v = logf(inv3_rin / inv3_rc);\n"
        + "      float inv3_lo = __inversion3D_color_low_threshold, inv3_hi = __inversion3D_color_high_threshold;\n"
        + "      if (inv3_lo > inv3_hi) { float inv3_tt = inv3_lo; inv3_lo = inv3_hi; inv3_hi = inv3_tt; }\n"
        + "      float inv3_range = inv3_hi - inv3_lo;\n"
        + "      float inv3_col;\n"
        + "      if (inv3_range <= 1.0e-12f) inv3_col = (inv3_v < inv3_lo) ? 0.f : 1.f;\n"
        + "      else if ((int) __inversion3D_color_gradient == 2) { float inv3_w = (inv3_v - inv3_lo) / inv3_range; inv3_col = inv3_w - floorf(inv3_w); }\n"
        + "      else inv3_col = (inv3_v - inv3_lo) / inv3_range;\n"
        + "      if (!(inv3_col >= 0.f)) inv3_col = 0.f;\n"
        + "      if (inv3_col > 1.f) inv3_col = 1.f;\n"
        + "      __pal = inv3_col;\n"
        + "    }\n"
        + "  } else {\n"
        + "    __px += __x;\n"
        + "    __py += __y;\n"
        + "    __pz += __z;\n"
        + "    __doHide = ((int) __inversion3D_hide_uninverted == 1);\n"
        + "  }\n"
        + "}\n";
  }

  // ---------------------------------------------------------------------------------------------
  // parameters
  // ---------------------------------------------------------------------------------------------

  @Override
  public String getName() {
    return "inversion3D";
  }

  /** whether boundary shape shp reads parameter p */
  private static boolean shapeUses(int shp, String p) {
    switch (shp) {
      case ELLIPSOID:
      case HYPERBOLOID:
        return p.equals(PARAM_A) || p.equals(PARAM_B) || p.equals(PARAM_C);
      case POLYHEDRON:
        return p.equals(PARAM_A) || p.equals(PARAM_TRUNCATE);
      case RHODONEA:
        return p.equals(PARAM_A) || p.equals(PARAM_B) || p.equals(PARAM_C) || p.equals(PARAM_D);
      case SUPERELLIPSOID:
        return p.equals(PARAM_A) || p.equals(PARAM_B) || p.equals(PARAM_C) || p.equals(PARAM_D) || p.equals(PARAM_E);
      case SUPERSHAPE:
        return p.equals(PARAM_A) || p.equals(PARAM_B) || p.equals(PARAM_C) || p.equals(PARAM_D) || p.equals(PARAM_E)
            || p.equals(PARAM_F) || p.equals(PARAM_M2);
      case CYLINDER:
        return p.equals(PARAM_A);
      default:
        return false;
    }
  }

  private static boolean isSphere(int shp) {
    return shp < 1 || shp >= SHAPE_COUNT;
  }

  /** whether a parameter applies to the current settings (only those are shown in the editor) */
  private boolean isVisible(String p) {
    boolean morphing = (morph != 0.0);
    if (p.equals(PARAM_A) || p.equals(PARAM_B) || p.equals(PARAM_C) || p.equals(PARAM_D) || p.equals(PARAM_E)
        || p.equals(PARAM_F) || p.equals(PARAM_M2) || p.equals(PARAM_TRUNCATE)) {
      return shapeUses(shape_mode, p) || (morphing && shapeUses(shape2_mode, p));
    }
    if (p.equals(PARAM_ROTATION) || p.equals(PARAM_TILT_X) || p.equals(PARAM_TILT_Y)) {
      return !isSphere(shape_mode) || (morphing && !isSphere(shape2_mode))
          || direct_color_measure == BOUNDARY_FACET || direct_color_measure == BOUNDARY_AZIMUTH;
    }
    if (p.equals(PARAM_RING_SCALE)) return ring_mode != IGNORE_RING;
    if (p.equals(PARAM_SHAPE_THICKNESS)) return draw_shape > 0.0;
    if (p.equals(PARAM_DIRECT_COLOR_GRADIENT) || p.equals(PARAM_COLOR_LOW_THRESH) || p.equals(PARAM_COLOR_HIGH_THRESH)) {
      return direct_color_measure != NONE;
    }
    return true; // scale, center, shape, shape2, morph, imode, hide_uninverted, ring_mode, pnorms, draw_shape,
                 // passthrough, color_measure
  }

  @Override
  public String[] getParameterNames() {
    int cnt = 0;
    for (int i = 0; i < ALL_PARAMS.length; i++) {
      if (isVisible(ALL_PARAMS[i])) cnt++;
    }
    String[] res = new String[cnt];
    int j = 0;
    for (int i = 0; i < ALL_PARAMS.length; i++) {
      if (isVisible(ALL_PARAMS[i])) res[j++] = ALL_PARAMS[i];
    }
    return res;
  }

  @Override
  public Object[] getParameterValues() {
    Object[] all = allParameterValues();
    int cnt = 0;
    for (int i = 0; i < ALL_PARAMS.length; i++) {
      if (isVisible(ALL_PARAMS[i])) cnt++;
    }
    Object[] res = new Object[cnt];
    int j = 0;
    for (int i = 0; i < ALL_PARAMS.length; i++) {
      if (isVisible(ALL_PARAMS[i])) res[j++] = all[i];
    }
    return res;
  }

  @Override
  public boolean dynamicParameterExpansion() {
    return true;
  }

  @Override
  public boolean dynamicParameterExpansion(String pName) {
    return PARAM_SHAPE.equalsIgnoreCase(pName) || PARAM_SHAPE2.equalsIgnoreCase(pName) || PARAM_MORPH.equalsIgnoreCase(pName)
        || PARAM_RING_MODE.equalsIgnoreCase(pName) || PARAM_DRAW_SHAPE.equalsIgnoreCase(pName)
        || PARAM_DIRECT_COLOR_MEASURE.equalsIgnoreCase(pName);
  }

  private Object[] allParameterValues() {
    return new Object[]{
        scale, rotation_pi_fraction, tilt_x_pi_fraction, tilt_y_pi_fraction,
        center_x, center_y, center_z,
        shape_mode, shape2_mode, morph,
        inversion_mode, hide_uninverted ? 1 : 0,
        a, b, c, d, e, f, m2, truncate,
        ring_mode, ring_scale,
        pnorm_point, pnorm_shape, pnorm_pmod, pnorm_smod,
        draw_shape, shape_thickness, passthrough,
        direct_color_measure, direct_color_gradient, color_low_thresh, color_high_thresh
    };
  }

  @Override
  public void setParameter(String pName, double pValue) {
    if (PARAM_SCALE.equalsIgnoreCase(pName)) {
      scale = pValue;
    } else if (PARAM_ROTATION.equalsIgnoreCase(pName)) {
      rotation_pi_fraction = pValue;
    } else if (PARAM_TILT_X.equalsIgnoreCase(pName)) {
      tilt_x_pi_fraction = pValue;
    } else if (PARAM_TILT_Y.equalsIgnoreCase(pName)) {
      tilt_y_pi_fraction = pValue;
    } else if (PARAM_CENTER_X.equalsIgnoreCase(pName)) {
      center_x = pValue;
    } else if (PARAM_CENTER_Y.equalsIgnoreCase(pName)) {
      center_y = pValue;
    } else if (PARAM_CENTER_Z.equalsIgnoreCase(pName)) {
      center_z = pValue;
    } else if (PARAM_SHAPE.equalsIgnoreCase(pName)) {
      shape_mode = (int) pValue;
    } else if (PARAM_SHAPE2.equalsIgnoreCase(pName)) {
      shape2_mode = (int) pValue;
    } else if (PARAM_MORPH.equalsIgnoreCase(pName)) {
      morph = pValue;
    } else if (PARAM_INVERSION_MODE.equalsIgnoreCase(pName)) {
      inversion_mode = (int) pValue;
    } else if (PARAM_HIDE_UNINVERTED.equalsIgnoreCase(pName)) {
      hide_uninverted = ((int) pValue == 1);
    } else if (PARAM_A.equalsIgnoreCase(pName)) {
      a = pValue;
    } else if (PARAM_B.equalsIgnoreCase(pName)) {
      b = pValue;
    } else if (PARAM_C.equalsIgnoreCase(pName)) {
      c = pValue;
    } else if (PARAM_D.equalsIgnoreCase(pName)) {
      d = pValue;
    } else if (PARAM_E.equalsIgnoreCase(pName)) {
      e = pValue;
    } else if (PARAM_F.equalsIgnoreCase(pName)) {
      f = pValue;
    } else if (PARAM_M2.equalsIgnoreCase(pName)) {
      m2 = pValue;
    } else if (PARAM_TRUNCATE.equalsIgnoreCase(pName)) {
      truncate = pValue;
    } else if (PARAM_RING_MODE.equalsIgnoreCase(pName)) {
      ring_mode = (int) pValue;
    } else if (PARAM_RING_SCALE.equalsIgnoreCase(pName)) {
      ring_scale = pValue;
    } else if (PARAM_PNORM_POINT.equalsIgnoreCase(pName)) {
      pnorm_point = pValue;
    } else if (PARAM_PNORM_SHAPE.equalsIgnoreCase(pName)) {
      pnorm_shape = pValue;
    } else if (PARAM_PNORM_PMOD.equalsIgnoreCase(pName)) {
      pnorm_pmod = pValue;
    } else if (PARAM_PNORM_SMOD.equalsIgnoreCase(pName)) {
      pnorm_smod = pValue;
    } else if (PARAM_DRAW_SHAPE.equalsIgnoreCase(pName)) {
      draw_shape = pValue;
    } else if (PARAM_SHAPE_THICKNESS.equalsIgnoreCase(pName)) {
      shape_thickness = pValue;
    } else if (PARAM_PASSTHROUGH.equalsIgnoreCase(pName)) {
      passthrough = pValue;
    } else if (PARAM_DIRECT_COLOR_MEASURE.equalsIgnoreCase(pName)) {
      direct_color_measure = (int) pValue;
    } else if (PARAM_DIRECT_COLOR_GRADIENT.equalsIgnoreCase(pName)) {
      direct_color_gradient = (int) pValue;
    } else if (PARAM_COLOR_LOW_THRESH.equalsIgnoreCase(pName)) {
      color_low_thresh = pValue;
    } else if (PARAM_COLOR_HIGH_THRESH.equalsIgnoreCase(pName)) {
      color_high_thresh = pValue;
    } else {
      throw new IllegalArgumentException(pName);
    }
  }

  private void randomizeShapeParams(int shp) {
    if (shp == POLYHEDRON) {
      int[] faces = {4, 6, 8, 12, 20};
      a = faces[(int) (Math.random() * faces.length)];
      truncate = (Math.random() < 0.4) ? 0.0 : Math.random() * 1.3;
    } else if (shp == RHODONEA) {
      a = (int) (Math.random() * 8.0 + 2.0);
      b = (int) (Math.random() * 4.0 + 1.0);
      c = Math.random() * 2.0 - 1.0;
      d = (int) (Math.random() * 4.0);
    } else if (shp == SUPERELLIPSOID) {
      d = Math.random() * 2.8 + 0.2;
      e = Math.random() * 2.8 + 0.2;
    } else if (shp == SUPERSHAPE) {
      c = (int) (Math.random() * 13 + 3);
      if (Math.random() < 0.5) c -= Math.random();
      m2 = (Math.random() < 0.5) ? 0.0 : (int) (Math.random() * 8 + 1);
    }
  }

  @Override
  public void randomize() {
    scale = Math.random() * 2.0 + 0.25;
    rotation_pi_fraction = Math.random() * 2.0 - 1.0;
    tilt_x_pi_fraction = (Math.random() < 0.5) ? 0.0 : Math.random() - 0.5;
    tilt_y_pi_fraction = (Math.random() < 0.5) ? 0.0 : Math.random() - 0.5;
    if (Math.random() < 0.3) {
      center_x = Math.random() - 0.5;
      center_y = Math.random() - 0.5;
      center_z = Math.random() - 0.5;
    } else {
      center_x = center_y = center_z = 0.0;
    }
    shape_mode = (int) (Math.random() * SHAPE_COUNT);
    shape2_mode = (int) (Math.random() * SHAPE_COUNT);
    morph = (Math.random() < 0.6) ? 0.0 : Math.random();
    a = Math.random() * 1.5 + 0.5;
    b = Math.random() * 1.5 + 0.5;
    c = Math.random() * 1.5 + 0.5;
    d = Math.random() * 1.5 + 0.5;
    e = Math.random() * 1.5 + 0.5;
    f = Math.random() * 1.5 + 0.5;
    m2 = 0.0;
    truncate = 0.0;
    randomizeShapeParams(shape_mode);
    inversion_mode = (int) (Math.random() * 3);
    hide_uninverted = Math.random() < 0.5;
    ring_mode = (int) (Math.random() * 3);
    if (scale < 1.0) {
      ring_scale = Math.random() * 1.5 + 1.0;
    } else {
      ring_scale = Math.random() * 0.6 + 0.4;
    }
    if (Math.random() < 0.5) {
      pnorm_point = pnorm_shape = 2.0;
      pnorm_pmod = pnorm_smod = 1.0;
    } else {
      pnorm_point = Math.random() * 2.0 + 1.0;
      pnorm_shape = Math.random() * 2.0 + 1.0;
      pnorm_pmod = Math.random() * 2.0;
      pnorm_smod = Math.random() * 4.8 + 0.2;
    }
    draw_shape = (Math.random() < 0.5) ? 0.0 : Math.random() * 0.3;
    shape_thickness = Math.random() * 15.0;
    passthrough = (Math.random() < 0.75) ? 0.0 : Math.random();
    direct_color_measure = (int) (Math.random() * COLOR_MEASURE_COUNT);
    direct_color_gradient = (int) (Math.random() * 2 + 1);
    color_low_thresh = Math.random();
    color_high_thresh = Math.random();
  }

  @Override
  public void mutate(double pAmount) {
    switch ((int) (Math.random() * 33)) {
      case 0: scale += mutateStep(scale, pAmount); break;
      case 1: rotation_pi_fraction += mutateStep(rotation_pi_fraction, pAmount); break;
      case 2: tilt_x_pi_fraction += mutateStep(tilt_x_pi_fraction, pAmount); break;
      case 3: tilt_y_pi_fraction += mutateStep(tilt_y_pi_fraction, pAmount); break;
      case 4: center_x += mutateStep(center_x, pAmount); break;
      case 5: center_y += mutateStep(center_y, pAmount); break;
      case 6: center_z += mutateStep(center_z, pAmount); break;
      case 7: shape_mode = (shape_mode + 1) % SHAPE_COUNT; break;
      case 8: shape2_mode = (shape2_mode + 1) % SHAPE_COUNT; break;
      case 9: morph += mutateStep(morph, pAmount); break;
      case 10: a += mutateStep(a, pAmount); break;
      case 11: b += mutateStep(b, pAmount); break;
      case 12: c += mutateStep(c, pAmount); break;
      case 13: d += mutateStep(d, pAmount); break;
      case 14: e += mutateStep(e, pAmount); break;
      case 15: f += mutateStep(f, pAmount); break;
      case 16: m2 += mutateStep(m2, pAmount); break;
      case 17: truncate += mutateStep(truncate, pAmount); break;
      case 18: inversion_mode = (inversion_mode + 1) % 3; break;
      case 19: hide_uninverted = !hide_uninverted; break;
      case 20: ring_mode = (ring_mode + 1) % 3; break;
      case 21: ring_scale += mutateStep(ring_scale, pAmount); break;
      case 22: pnorm_point += mutateStep(pnorm_point, pAmount); break;
      case 23: pnorm_shape += mutateStep(pnorm_shape, pAmount); break;
      case 24: pnorm_pmod += mutateStep(pnorm_pmod, pAmount); break;
      case 25: pnorm_smod += mutateStep(pnorm_smod, pAmount); break;
      case 26: draw_shape += mutateStep(draw_shape, pAmount); break;
      case 27: shape_thickness += mutateStep(shape_thickness, pAmount); break;
      case 28: passthrough += mutateStep(passthrough, pAmount); break;
      case 29: direct_color_measure = (direct_color_measure + 1) % COLOR_MEASURE_COUNT; break;
      case 30: direct_color_gradient = (direct_color_gradient % 2) + 1; break;
      case 31: color_low_thresh += mutateStep(color_low_thresh, pAmount); break;
      default: color_high_thresh += mutateStep(color_high_thresh, pAmount); break;
    }
  }

  @Override
  public VariationFuncType[] getVariationTypes() {
    return new VariationFuncType[]{VariationFuncType.VARTYPE_3D, VariationFuncType.VARTYPE_SIMULATION, VariationFuncType.VARTYPE_SUPPORTS_GPU};
  }
}
