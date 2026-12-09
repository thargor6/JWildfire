/*
  JWildfire - an image and animation processor written in Java
  Copyright (C) 1995-2021 Andreas Maschke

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
  kleinian3D v3.1 - a whole Kleinian group in a single variation.

  Every call picks one generator of the group at random (a mirror sphere, a screw, or a translation)
  and applies it, so one xform with this variation runs the full chaos game of the group.

  SPACE
  space        0 ball: mirrors placed from an arrangement, structure on/inside the midsphere
               1 half-space: periodic domes over the plane z = 0 (upper half-space model)

  ARRANGEMENT (space 0)
  arrangement  0 tetrahedron (4), 1 octahedron (6), 2 cube (8), 3 icosahedron (12), 4 dodecahedron (20),
               5 cuboctahedron (12), 6 icosidodecahedron (30), 7 ring of n, 8 antiprism of n (2n)
  n            generator count for ring / antiprism (3..48)
  height       antiprism ring separation, 1 = all edges equal
  poles        ring only: distance of two pole spheres on the z axis (0 = none); their radius is
               chosen so they touch the ring
  scale        overall size (generators sit at distance scale from the center; in half-space it
               scales the lattice)
  radius       generator radius as a multiple of the tangent radius (1 = neighbours touch)
  alternate    radius multiplier for one half of the generators (cube: the two inscribed tetrahedra,
               dodecahedron: its inscribed cube, antiprism: top vs bottom ring, ring: every other one)
  rotation     rotation of the whole arrangement about z (units of pi)
  tilt         tilt of the whole arrangement about x (units of pi)
  stretch      scales the generator positions along z (before rotation/tilt)

  MIRRORS
  mirrors      0 vertex spheres (the generators) - the limit set is a shell on the midsphere
               1 face spheres (one per face, polyhedra 0..4 only) - the dual group
               2 vertex + face spheres - a hyperbolic honeycomb that tiles the inside of the midsphere
  inner        selection weight of the inner sphere (0 = none); in half-space: of the dual dome
               in the middle of each lattice cell (on a strip it sits between neighbouring domes,
               so it needs radius < 1)
  inner_radius inner / dual radius as a multiple of the radius that touches the generators
  outer        selection weight of an enclosing sphere that touches all generators from outside (0 = none)
  outer_radius outer radius multiplier
  squareness   superellipsoid exponent of the generators and inner sphere: 1 sphere, < 1 boxy,
               2 octahedral, > 2 star (face and outer spheres stay round)
  align        0 = generator shapes aligned with the world axes, 1 = aligned radially (ball only)

  The midsphere (radius sqrt(1 - r^2) for generators of radius r at distance 1) crosses every vertex
  and face sphere at right angles, so these inversions map its inside to its inside: the limit set lies
  on it, and anything seeded inside it stays inside.

  SCREW (a loxodromic generator: spirals)
  screw        selection weight of the screw (0 = none); it and its inverse are used equally often
  screw_scale  scale factor per application (> 1)
  screw_angle  twist per application (units of pi)
  screw_tilt   ball: tilt of the screw axis away from z (units of pi)
  screw_turn   ball: turn of the screw axis about z (units of pi)
  In the ball the screw fixes the two points where its axis meets the midsphere and spirals out of one
  into the other; it preserves the midsphere, so it combines with every fill mode. In half-space it
  scales and twists about the vertical axis through the origin.

  HALF-SPACE (space 1)
  lattice      0 strip (period along x), 1 square, 2 hexagonal
  period       lattice spacing; a dome of radius radius * period / 2 sits on every lattice point
  translate    selection weight of extra lattice translations (default 0). Every dome step already
               uses one of the dome copies nearest the point, so translations are optional; with
               fill they also carry seeds along unchanged, which makes the seed regions visible
  tiles        how many periods are shown: points are wrapped onto a tiles x tiles patch (exact,
               since the structure is periodic), so it stays in frame

  DYNAMICS AND FILL
  mode         0 group walk (always invert), 1 contract (only invert points outside the chosen mirror;
               screw and translations are always applied)
  fill         probability per call of dropping a seed point; the group copies the seeded region into
               every level of the structure
  fill_mode    0 balls   - inside the generators (outside fill)
               1 bubbles - on the generator surfaces (outside fill)
               2 gap     - between the generators (outside fill)
               3 cells   - inside the midsphere, outside all mirrors (inside fill)
               4 walls   - on the mirror surfaces, inside the midsphere (inside fill: honeycomb walls)
               in half-space: 0/1 inside/on the domes, 2/3 the space above the domes, 4 dome surfaces
  fill_size    shrinks ball / bubble seeds toward their centers (0..1, fill_mode 0 and 1)
  show_seeds   0 = seeds are iterated but not drawn (default), 1 = draw them too
  cutaway      0 off, 1/2/3 = do not draw output points whose x/y/z is above cut_offset
               (they are still iterated), to look inside filled structures
  cut_offset   position of the cut plane
  color_mode   0 off, 1 mirror slot (screw = 0.5), 2 depth (each inversion or screw since the last seed
               moves the color toward 1); translations never change the color
  color_speed  blend amount per step for color_mode 1 and 2
  For color_mode 2 set the xform's color speed to 0 (symmetry 1) so the variation alone drives color.

  Only the parameters that apply to the current settings are shown in the editor (for example the
  arrangement parameters only in space 0, the lattice parameters only in space 1, screw_scale only when
  screw > 0, fill_mode only when fill > 0); hidden parameters keep their values and have no effect.

  Parameters and defaults of v1 and v2 are unchanged, so their flames render the same.
  Written without inner classes, generics or static imports so it can also be pasted into custom_wf_full.
  Supports GPU rendering (FARender).
*/

package org.jwildfire.create.tina.variation;

import org.jwildfire.create.tina.base.Layer;
import org.jwildfire.create.tina.base.XForm;
import org.jwildfire.create.tina.base.XYZPoint;

public class Kleinian3DFunc extends VariationFunc implements SupportsGPU {
  private static final long serialVersionUID = 1L;

  private static final String PARAM_SPACE = "space";
  private static final String PARAM_ARRANGEMENT = "arrangement";
  private static final String PARAM_N = "n";
  private static final String PARAM_HEIGHT = "height";
  private static final String PARAM_POLES = "poles";
  private static final String PARAM_SCALE = "scale";
  private static final String PARAM_RADIUS = "radius";
  private static final String PARAM_ALTERNATE = "alternate";
  private static final String PARAM_ROTATION = "rotation";
  private static final String PARAM_TILT = "tilt";
  private static final String PARAM_STRETCH = "stretch";
  private static final String PARAM_MIRRORS = "mirrors";
  private static final String PARAM_INNER = "inner";
  private static final String PARAM_INNER_RADIUS = "inner_radius";
  private static final String PARAM_OUTER = "outer";
  private static final String PARAM_OUTER_RADIUS = "outer_radius";
  private static final String PARAM_SQUARENESS = "squareness";
  private static final String PARAM_ALIGN = "align";
  private static final String PARAM_SCREW = "screw";
  private static final String PARAM_SCREW_SCALE = "screw_scale";
  private static final String PARAM_SCREW_ANGLE = "screw_angle";
  private static final String PARAM_SCREW_TILT = "screw_tilt";
  private static final String PARAM_SCREW_TURN = "screw_turn";
  private static final String PARAM_LATTICE = "lattice";
  private static final String PARAM_PERIOD = "period";
  private static final String PARAM_TRANSLATE = "translate";
  private static final String PARAM_TILES = "tiles";
  private static final String PARAM_MODE = "mode";
  private static final String PARAM_FILL = "fill";
  private static final String PARAM_FILL_MODE = "fill_mode";
  private static final String PARAM_FILL_SIZE = "fill_size";
  private static final String PARAM_SHOW_SEEDS = "show_seeds";
  private static final String PARAM_CUTAWAY = "cutaway";
  private static final String PARAM_CUT_OFFSET = "cut_offset";
  private static final String PARAM_COLOR_MODE = "color_mode";
  private static final String PARAM_COLOR_SPEED = "color_speed";

  private static final String[] ALL_PARAMS = {
      PARAM_SPACE, PARAM_ARRANGEMENT, PARAM_N, PARAM_HEIGHT, PARAM_POLES,
      PARAM_SCALE, PARAM_RADIUS, PARAM_ALTERNATE, PARAM_ROTATION, PARAM_TILT, PARAM_STRETCH,
      PARAM_MIRRORS, PARAM_INNER, PARAM_INNER_RADIUS, PARAM_OUTER, PARAM_OUTER_RADIUS,
      PARAM_SQUARENESS, PARAM_ALIGN,
      PARAM_SCREW, PARAM_SCREW_SCALE, PARAM_SCREW_ANGLE, PARAM_SCREW_TILT, PARAM_SCREW_TURN,
      PARAM_LATTICE, PARAM_PERIOD, PARAM_TRANSLATE, PARAM_TILES,
      PARAM_MODE,
      PARAM_FILL, PARAM_FILL_MODE, PARAM_FILL_SIZE, PARAM_SHOW_SEEDS,
      PARAM_CUTAWAY, PARAM_CUT_OFFSET,
      PARAM_COLOR_MODE, PARAM_COLOR_SPEED
  };

  private static final double PHI = (1.0 + Math.sqrt(5.0)) / 2.0;
  private static final double INV_PHI = PHI - 1.0;
  private static final double TINY = 1.0e-12;
  private static final int ARRANGEMENT_COUNT = 9;

  private int space = 0;
  private int arrangement = 0;
  private int n = 6;
  private double height = 1.0;
  private double poles = 0.0;
  private double scale = 1.0;
  private double radius = 1.0;
  private double alternate = 1.0;
  private double rotation = 0.0;
  private double tilt = 0.0;
  private double stretch = 1.0;
  private int mirrors = 0;
  private double inner = 1.0;
  private double inner_radius = 1.0;
  private double outer = 0.0;
  private double outer_radius = 1.0;
  private double squareness = 1.0;
  private int align = 0;
  private double screw = 0.0;
  private double screw_scale = 1.5;
  private double screw_angle = 0.25;
  private double screw_tilt = 0.0;
  private double screw_turn = 0.0;
  private int lattice = 1;
  private double period = 1.0;
  private double translate = 0.0;
  private int tiles = 5;
  private int mode = 0;
  private double fill = 0.0;
  private int fill_mode = 0;
  private double fill_size = 1.0;
  private int show_seeds = 0;
  private int cutaway = 0;
  private double cut_offset = 0.0;
  private int color_mode = 1;
  private double color_speed = 0.5;

  // derived in init()
  private int nVert = 4, nFace = 0, NV = 4, NF = 0;
  private double rGen = 1.0, rPole = 0.0, poleD = 0.0, rho = 1.0, hh = 0.0;
  private double rIn = 0.0, rOut = 0.0, innerW = 0.0, outerW = 0.0;
  private double Rm = 0.0, dF = 0.0, RF = 0.0, bound = 2.0;
  private double m00 = 1, m01 = 0, m02 = 0, m10 = 0, m11 = 1, m12 = 0, m20 = 0, m21 = 0, m22 = 1;
  private double screwW = 0.0, transW = 0.0;
  private int nDir = 2;
  private double sax = 0.0, say = 0.0, saz = 1.0, sR0 = 1.0, sK = 1.5, sCos = 1.0, sSin = 0.0;
  private double per = 1.0, tbx = 0.0, tby = 1.0, dualX = 0.5, dualY = 0.5;
  private double hsOx = 0.0, hsOy = 0.0; // lattice offset of the dome used by mirror() in half-space
  // scratch
  private double vx, vy, vz;
  private int mtype;
  private double rx, ry, rz;

  // ---------------------------------------------------------------------------------------------
  // arrangement geometry (array free, so the identical logic runs on the GPU)
  // ---------------------------------------------------------------------------------------------

  private static int vertexCount(int arr, int nn, boolean hasPoles) {
    switch (arr) {
      case 1: return 6;
      case 2: return 8;
      case 3: return 12;
      case 4: return 20;
      case 5: return 12;
      case 6: return 30;
      case 7: return nn + (hasPoles ? 2 : 0);
      case 8: return 2 * nn;
      default: return 4;
    }
  }

  private static int faceCount(int arr) {
    switch (arr) {
      case 0: return 4;
      case 1: return 8;
      case 2: return 6;
      case 3: return 20;
      case 4: return 12;
      default: return 0;
    }
  }

  /** cosine of the angle between face center and its vertices (= inradius / circumradius) */
  private static double faceVertexCos(int arr) {
    if (arr == 0) return 1.0 / 3.0;
    if (arr == 1 || arr == 2) return 1.0 / Math.sqrt(3.0);
    return Math.sqrt((5.0 + 2.0 * Math.sqrt(5.0)) / 15.0);
  }

  private void setA(int i) {
    vx = ((i & 1) != 0) ? -1.0 : 1.0;
    vy = ((i & 2) != 0) ? -1.0 : 1.0;
    vz = ((i & 4) != 0) ? -1.0 : 1.0;
  }

  private void setB(int kk, double u, double v) {
    int p = kk / 4;
    int i = kk % 4;
    double su = ((i & 1) != 0) ? -u : u;
    double sv = ((i & 2) != 0) ? -v : v;
    if (p == 0) { vx = 0.0; vy = su; vz = sv; }
    else if (p == 1) { vx = sv; vy = 0.0; vz = su; }
    else { vx = su; vy = sv; vz = 0.0; }
  }

  private void setAxis(int k) {
    int ax = k / 2;
    double s = ((k & 1) != 0) ? -1.0 : 1.0;
    vx = (ax == 0) ? s : 0.0;
    vy = (ax == 1) ? s : 0.0;
    vz = (ax == 2) ? s : 0.0;
  }

  private void normalizeV() {
    double len = Math.sqrt(vx * vx + vy * vy + vz * vz);
    if (len > 0.0) {
      vx /= len;
      vy /= len;
      vz /= len;
    }
  }

  private void rawVertex(int k) {
    switch (arrangement) {
      case 1: setAxis(k); break;
      case 2: setA(k); break;
      case 3: setB(k, 1.0, PHI); break;
      case 4: if (k < 8) setA(k); else setB(k - 8, INV_PHI, PHI); break;
      case 5: setB(k, 1.0, 1.0); break;
      case 6:
        if (k < 6) {
          setAxis(k);
        } else {
          int kk = k - 6;
          int p = kk / 8;
          int i = kk % 8;
          double a = ((i & 1) != 0) ? -0.5 : 0.5;
          double b = ((i & 2) != 0) ? -PHI / 2.0 : PHI / 2.0;
          double c = ((i & 4) != 0) ? -PHI * PHI / 2.0 : PHI * PHI / 2.0;
          if (p == 0) { vx = a; vy = b; vz = c; }
          else if (p == 1) { vx = c; vy = a; vz = b; }
          else { vx = b; vy = c; vz = a; }
        }
        break;
      case 7:
        if (k < n) {
          double t = 2.0 * Math.PI * k / n;
          vx = Math.cos(t); vy = Math.sin(t); vz = 0.0;
        } else {
          vx = 0.0; vy = 0.0; vz = (k == n) ? 1.0 : -1.0;
        }
        return;
      case 8: {
        int kk = (k < n) ? k : k - n;
        double t = 2.0 * Math.PI * kk / n + ((k < n) ? 0.0 : Math.PI / n);
        vx = rho * Math.cos(t); vy = rho * Math.sin(t); vz = (k < n) ? hh : -hh;
        return;
      }
      default: {
        int i = (k == 0) ? 0 : (k == 1) ? 3 : (k == 2) ? 5 : 6;
        setA(i);
        break;
      }
    }
    normalizeV();
  }

  private void rawFace(int k) {
    switch (arrangement) {
      case 0: { int i = (k == 0) ? 1 : (k == 1) ? 2 : (k == 2) ? 4 : 7; setA(i); break; }
      case 1: setA(k); break;
      case 2: setAxis(k); break;
      case 3: if (k < 8) setA(k); else setB(k - 8, PHI, INV_PHI); break;
      default: setB(k, PHI, 1.0); break;
    }
    normalizeV();
  }

  private int altClass(int k) {
    switch (arrangement) {
      case 2: return Integer.bitCount(k) & 1;
      case 4: return (k < 8) ? 1 : 0;
      case 6: return (k < 6) ? 1 : 0;
      case 8: return (k >= n) ? 1 : 0;
      default: return k & 1;
    }
  }

  private void place() {
    double x = vx, y = vy, z = vz * stretch;
    vx = m00 * x + m01 * y + m02 * z;
    vy = m10 * x + m11 * y + m12 * z;
    vz = m20 * x + m21 * y + m22 * z;
  }

  /** center (vx,vy,vz), type (mtype: 0 vertex, 1 face, 2 inner/dual, 3 outer) and radius of mirror k */
  private double mirror(int k) {
    if (space == 1) {
      if (k == 0) {
        mtype = 0;
        vx = hsOx; vy = hsOy; vz = 0.0;
        return rGen;
      }
      vz = 0.0;
      if (k == 1) {
        mtype = 2;
        vx = dualX + hsOx;
        vy = dualY + hsOy;
        return rIn;
      }
      mtype = 3;
      vx = vy = 0.0;
      return 0.0;
    }
    if (k < NV) {
      mtype = 0;
      rawVertex(k);
      double r;
      if (arrangement == 7 && k >= n) {
        vz *= poleD;
        r = rPole;
      } else {
        r = (altClass(k) == 1) ? rGen * alternate : rGen;
      }
      place();
      return r;
    }
    if (k < NV + NF) {
      mtype = 1;
      rawFace(k - NV);
      vx *= dF;
      vy *= dF;
      vz *= dF;
      place();
      return RF;
    }
    vx = vy = vz = 0.0;
    if (k == NV + NF) {
      mtype = 2;
      return rIn;
    }
    mtype = 3;
    return rOut;
  }

  private double boundary(double r, double dx, double dy, double dz) {
    if (mtype == 1 || mtype == 3) {
      return r;
    }
    if (space == 1) {
      return shapeRadius(r, dx, dy, dz, 0.0, 0.0, 0.0);
    }
    return shapeRadius(r, dx, dy, dz, vx, vy, vz);
  }

  private double shapeRadius(double r, double dx, double dy, double dz, double nx, double ny, double nz) {
    double e = squareness;
    if (Math.abs(e - 1.0) < 1.0e-9) {
      return r;
    }
    double lx = dx, ly = dy, lz = dz;
    if (align == 1 && (nx * nx + ny * ny + nz * nz) > 1.0e-6) {
      double nl = Math.sqrt(nx * nx + ny * ny + nz * nz);
      nx /= nl; ny /= nl; nz /= nl;
      double hx = 0.0, hy = 0.0, hz = 1.0;
      if (Math.abs(nz) > 0.9) { hx = 1.0; hz = 0.0; }
      double ux = hy * nz - hz * ny, uy = hz * nx - hx * nz, uz = hx * ny - hy * nx;
      double ul = Math.sqrt(ux * ux + uy * uy + uz * uz);
      ux /= ul; uy /= ul; uz /= ul;
      double wx = ny * uz - nz * uy, wy = nz * ux - nx * uz, wz = nx * uy - ny * ux;
      lx = dx * ux + dy * uy + dz * uz;
      ly = dx * wx + dy * wy + dz * wz;
      lz = dx * nx + dy * ny + dz * nz;
    }
    double p = 2.0 / Math.max(Math.abs(e), 1.0e-3);
    double ax = Math.abs(lx), ay = Math.abs(ly), az = Math.abs(lz);
    double m = Math.max(ax, Math.max(ay, az));
    if (!(m > 0.0)) return r;
    ax /= m; ay /= m; az /= m;
    double F = Math.pow(ax, p) + Math.pow(ay, p) + Math.pow(az, p);
    return r / m * Math.pow(F, -1.0 / p);
  }

  private double shapeBoundFactor() {
    double e = Math.abs(squareness);
    if (Math.abs(squareness - 1.0) < 1.0e-9 || e >= 1.0) return 1.0;
    double p = 2.0 / Math.max(e, 1.0e-3);
    return Math.pow(3.0, 0.5 - 1.0 / p);
  }

  @Override
  public void init(FlameTransformationContext pContext, Layer pLayer, XForm pXForm, double pAmount) {
    int nn = Math.max(3, Math.min(48, n));
    n = nn;
    rho = 1.0;
    hh = 0.0;
    poleD = 0.0;
    rPole = 0.0;
    double ar = Math.PI * rotation, at = Math.PI * tilt;
    double cr = Math.cos(ar), sr = Math.sin(ar), ct = Math.cos(at), st = Math.sin(at);
    m00 = cr; m01 = -sr * ct; m02 = sr * st;
    m10 = sr; m11 = cr * ct; m12 = -cr * st;
    m20 = 0.0; m21 = st; m22 = ct;

    if (space == 1) {
      per = (Math.abs(period) > 1.0e-6) ? Math.abs(period) : 1.0e-6;
      rGen = Math.max(radius, 1.0e-3) * 0.5 * per;
      double dualDist;
      if (lattice == 0) {
        tbx = 0.0; tby = 0.0;
        dualX = 0.5 * per; dualY = 0.0;
        dualDist = 0.5 * per;
      } else if (lattice == 2) {
        tbx = 0.5 * per; tby = per * Math.sqrt(3.0) / 2.0;
        dualX = 0.5 * per; dualY = per / (2.0 * Math.sqrt(3.0));
        dualDist = per / Math.sqrt(3.0);
      } else {
        tbx = 0.0; tby = per;
        dualX = 0.5 * per; dualY = 0.5 * per;
        dualDist = per / Math.sqrt(2.0);
      }
      nVert = 1;
      nFace = 0;
      NV = 1;
      NF = 0;
      Rm = 0.0;
      dF = 0.0;
      RF = 0.0;
      double dualTangent = dualDist - rGen;
      rIn = (inner > 0.0 && dualTangent > 0.0) ? inner_radius * dualTangent : 0.0;
      if (rIn < 1.0e-3 * per) rIn = 0.0;
      innerW = (rIn > 0.0) ? inner : 0.0;
      rOut = 0.0;
      outerW = 0.0;
      transW = (translate > 0.0) ? translate : 0.0;
      nDir = (lattice == 0) ? 2 : 4;
      bound = per;
    } else {
      double tangent;
      switch (arrangement) {
        case 1: tangent = Math.sqrt(0.5); break;
        case 2: tangent = Math.sqrt(1.0 / 3.0); break;
        case 3: tangent = Math.sqrt((1.0 - 1.0 / Math.sqrt(5.0)) / 2.0); break;
        case 4: tangent = Math.sqrt((1.0 - Math.sqrt(5.0) / 3.0) / 2.0); break;
        case 5: tangent = 0.5; break;
        case 6: tangent = Math.sin(Math.PI / 10.0); break;
        case 7: tangent = Math.sin(Math.PI / nn); break;
        case 8: {
          double kq = (Math.cos(Math.PI / nn) - Math.cos(2.0 * Math.PI / nn)) / 2.0;
          hh = Math.min(0.999, Math.abs(height) * Math.sqrt(kq / (1.0 + kq)));
          rho = Math.sqrt(1.0 - hh * hh);
          double inRing = rho * Math.sin(Math.PI / nn);
          double cross = 0.5 * Math.sqrt(2.0 * rho * rho * (1.0 - Math.cos(Math.PI / nn)) + 4.0 * hh * hh);
          tangent = Math.min(inRing, cross);
          break;
        }
        default: tangent = Math.sqrt(2.0 / 3.0); break;
      }
      rGen = Math.max(radius, 1.0e-3) * tangent;
      if (arrangement == 7 && poles > 0.0) {
        double rp = Math.sqrt(1.0 + poles * poles) - rGen;
        if (rp > 1.0e-3) {
          poleD = poles;
          rPole = rp;
        }
      }
      nVert = vertexCount(arrangement, nn, rPole > 0.0);
      Rm = (rGen < 0.999) ? Math.sqrt(1.0 - rGen * rGen) : 0.0;
      nFace = faceCount(arrangement);
      boolean faces = (nFace > 0 && Rm > 0.0);
      if (faces) {
        dF = Rm * Rm / faceVertexCos(arrangement);
        faces = dF > Rm * 1.000001;
        RF = faces ? Math.sqrt(dF * dF - Rm * Rm) : 0.0;
      }
      NV = (mirrors == 1 && faces) ? 0 : nVert;
      NF = (mirrors != 0 && faces) ? nFace : 0;
      double inTangent = 1.0 - rGen;
      rIn = (inner > 0.0 && inTangent > 0.0) ? inner_radius * inTangent : 0.0;
      if (rIn < 1.0e-3) rIn = 0.0;
      innerW = (rIn > 0.0) ? inner : 0.0;
      rOut = (outer > 0.0) ? Math.abs(outer_radius) * (1.0 + rGen) : 0.0;
      outerW = (rOut > 0.0) ? outer : 0.0;
      transW = 0.0;
      nDir = 2;
      double maxR = Math.max(rGen, Math.max(rGen * Math.abs(alternate), rPole));
      double maxD = Math.max(1.0, Math.abs(stretch)) * Math.max(1.0, poleD);
      bound = maxD + maxR;
    }

    // screw
    screwW = (screw > 0.0) ? screw : 0.0;
    sK = Math.max(Math.abs(screw_scale), 1.0e-6);
    sCos = Math.cos(Math.PI * screw_angle);
    sSin = Math.sin(Math.PI * screw_angle);
    double stl = Math.PI * screw_tilt, stu = Math.PI * screw_turn;
    sax = Math.sin(stu) * Math.sin(stl);
    say = -Math.cos(stu) * Math.sin(stl);
    saz = Math.cos(stl);
    sR0 = (Rm > 0.0) ? Rm : 1.0;
  }

  /**
   * weighted generator choice. withAll = false for seeds (mirrors and inner only).
   * Returns: 0..base-1 mirror, base inner/dual, base+1 outer, base+2 screw, base+3 inverse screw,
   * base+4+d translation direction d (+a, -a, +b, -b), or -1 if there is nothing to pick.
   */
  private int pick(FlameTransformationContext pContext, boolean withAll) {
    int base = NV + NF;
    double W = base + innerW + (withAll ? outerW + screwW + transW : 0.0);
    if (!(W > 0.0)) return -1;
    double t = pContext.random() * W;
    int k = (int) t;
    if (k < base) return k;
    double x = t - base;
    if (innerW > 0.0 && x < innerW) return base;
    x -= innerW;
    if (withAll) {
      if (outerW > 0.0 && x < outerW) return base + 1;
      x -= outerW;
      if (screwW > 0.0 && x < screwW) return (x < 0.5 * screwW) ? base + 2 : base + 3;
      x -= screwW;
      if (transW > 0.0 && x < transW) {
        int d = (int) (x / transW * nDir);
        if (d >= nDir) d = nDir - 1;
        if (d < 0) d = 0;
        return base + 4 + d;
      }
      if (outerW > 0.0) return base + 1;
    }
    if (innerW > 0.0) return base;
    return base - 1;
  }

  /** half-space: inside any dome (all lattice copies near the point) */
  private boolean insideAnyHS(double x, double y, double z) {
    hsOx = 0.0;
    hsOy = 0.0;
    double v = (lattice == 0) ? 0.0 : y / tby;
    double u = (x - v * tbx) / per;
    double u0 = Math.floor(u), v0 = Math.floor(v);
    int nv = (lattice == 0) ? 1 : 2;
    int cnt = (rIn > 0.0) ? 2 : 1;
    for (int j = 0; j < cnt; j++) {
      double r = mirror(j);
      double ox = vx, oy = vy;
      for (int a = 0; a < 2; a++) {
        for (int b = 0; b < nv; b++) {
          double uu = u0 + a, vv = (lattice == 0) ? 0.0 : v0 + b;
          double cx = ox + uu * per + vv * tbx, cy = oy + vv * tby;
          double dx = x - cx, dy = y - cy, dz = z;
          double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
          if (d < TINY) return true;
          if (d < boundary(r, dx / d, dy / d, dz / d)) return true;
        }
      }
    }
    return false;
  }

  /** inside any vertex / face / inner mirror (ball) */
  private boolean insideAny(double x, double y, double z) {
    int cnt = NV + NF + ((rIn > 0.0) ? 1 : 0);
    for (int k = 0; k < cnt; k++) {
      double r = mirror(k);
      double dx = x - vx, dy = y - vy, dz = z - vz;
      double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
      if (d < TINY) return true;
      if (d < boundary(r, dx / d, dy / d, dz / d)) return true;
    }
    return false;
  }

  /** half-space: picks one of the copies of dome k nearest (x,y) (3x3 neighbourhood, 3 on a strip) */
  private void chooseNeighbour(FlameTransformationContext pContext, double x, double y, int k) {
    double ox = (k == 0) ? 0.0 : dualX, oy = (k == 0) ? 0.0 : dualY;
    double xx = x - ox, yy = y - oy;
    double v = (lattice == 0) ? 0.0 : yy / tby;
    double u = (xx - v * tbx) / per;
    double un = Math.floor(u + 0.5), vn = (lattice == 0) ? 0.0 : Math.floor(v + 0.5);
    int m = (lattice == 0) ? 3 : 9;
    int idx = (int) (pContext.random() * m);
    if (idx >= m) idx = m - 1;
    double du = un + (idx % 3) - 1;
    double dv = (lattice == 0) ? 0.0 : vn + (idx / 3) - 1;
    hsOx = du * per + dv * tbx;
    hsOy = dv * tby;
  }

  /** half-space: places the dome used by mirror() in a random cell of the tile window */
  private void chooseCell(FlameTransformationContext pContext) {
    double T = Math.max(1, tiles);
    double cu = Math.floor(pContext.random() * T);
    double cv = Math.floor(pContext.random() * T);
    if (lattice == 0) cv = 0.0;
    hsOx = cu * per + cv * tbx;
    hsOy = cv * tby;
  }

  /** wraps (rx, ry) onto the tiles x tiles patch of the lattice (half-space) */
  private void wrap() {
    double T = Math.max(1, tiles);
    double v = (lattice == 0) ? 0.0 : ry / tby;
    double u = (rx - v * tbx) / per;
    u -= T * Math.floor(u / T + 0.5);
    if (lattice != 0) {
      v -= T * Math.floor(v / T + 0.5);
      rx = u * per + v * tbx;
      ry = v * tby;
    } else {
      rx = u * per;
    }
  }

  /** applies the screw (fwd) or its inverse to (x,y,z); result in rx, ry, rz; false if undefined */
  private boolean applyScrew(double x, double y, double z, boolean fwd) {
    double k = fwd ? sK : 1.0 / sK;
    double s = fwd ? sSin : -sSin;
    if (space == 1) {
      rx = k * (sCos * x - s * y);
      ry = k * (s * x + sCos * y);
      rz = k * z;
      return true;
    }
    double bx = -sR0 * sax, by = -sR0 * say, bz = -sR0 * saz;
    double rho2 = 4.0 * sR0 * sR0;
    double off = rho2 / (2.0 * sR0);
    double px = x - bx, py = y - by, pz = z - bz;
    double pp = px * px + py * py + pz * pz;
    if (pp < TINY) {
      rx = bx; ry = by; rz = bz;
      return true;
    }
    double qx = rho2 * px / pp - off * sax;
    double qy = rho2 * py / pp - off * say;
    double qz = rho2 * pz / pp - off * saz;
    // rotate about the axis (Rodrigues) and scale
    double dot = qx * sax + qy * say + qz * saz;
    double cxp = say * qz - saz * qy, cyp = saz * qx - sax * qz, czp = sax * qy - say * qx;
    double wx = k * (qx * sCos + cxp * s + sax * dot * (1.0 - sCos)) + off * sax;
    double wy = k * (qy * sCos + cyp * s + say * dot * (1.0 - sCos)) + off * say;
    double wz = k * (qz * sCos + czp * s + saz * dot * (1.0 - sCos)) + off * saz;
    double ww = wx * wx + wy * wy + wz * wz;
    if (ww < TINY) return false;
    rx = bx + rho2 * wx / ww;
    ry = by + rho2 * wy / ww;
    rz = bz + rho2 * wz / ww;
    return true;
  }

  private boolean cutHidden(double x, double y, double z) {
    if (cutaway == 0) return false;
    double c = (cutaway == 1) ? x : (cutaway == 2) ? y : z;
    return c > cut_offset;
  }

  private double slotOf(int k) {
    if (k >= NV + NF) {
      return (k == NV + NF) ? 1.0 : 0.0;
    }
    return k / (double) Math.max(NV + NF - 1, 1);
  }

  @Override
  public void transform(FlameTransformationContext pContext, XForm pXForm, XYZPoint pAffineTP, XYZPoint pVarTP, double pAmount) {
    double sc = (Math.abs(scale) > TINY) ? scale : TINY;
    double c0 = pAffineTP.color;

    if (fill > 0.0 && pContext.random() < fill) {
      double ox = 0.0, oy = 0.0, oz = 0.0;
      double slot = -1.0;
      if (space == 1 && (fill_mode == 2 || fill_mode == 3)) {
        // the space above the domes, within one lattice cell
        double T = Math.max(1, tiles);
        for (int t = 0; t < 24; t++) {
          double u = pContext.random() * T;
          double v = pContext.random() * ((lattice == 0) ? 1.0 : T);
          double z = pContext.random() * per;
          double x, y;
          if (lattice == 0) {
            x = u * per;
            y = (2.0 * v - 1.0) * per;
          } else {
            x = u * per + v * tbx;
            y = v * tby;
          }
          if (insideAnyHS(x, y, z)) continue;
          ox = x; oy = y; oz = z;
          slot = 1.0;
          break;
        }
      } else if (space == 1 && fill_mode == 4) {
        // dome surfaces
        int k = pick(pContext, false);
        if (k >= 0) {
          chooseCell(pContext);
          double r = mirror(k);
          double uz = pContext.random();
          double ph = 2.0 * Math.PI * pContext.random();
          double rr = Math.sqrt(Math.max(0.0, 1.0 - uz * uz));
          double ux = rr * Math.cos(ph), uy = rr * Math.sin(ph);
          double R = boundary(r, ux, uy, uz);
          ox = vx + R * ux; oy = vy + R * uy; oz = vz + R * uz;
          slot = slotOf(k);
        }
      } else if (space == 0 && fill_mode == 2) {
        for (int t = 0; t < 24; t++) {
          double x = (2.0 * pContext.random() - 1.0) * bound;
          double y = (2.0 * pContext.random() - 1.0) * bound;
          double z = (2.0 * pContext.random() - 1.0) * bound;
          if (x * x + y * y + z * z >= bound * bound) continue;
          if (insideAny(x, y, z)) continue;
          ox = x; oy = y; oz = z;
          slot = 1.0;
          break;
        }
      } else if (space == 0 && fill_mode == 3 && Rm > 0.0) {
        for (int t = 0; t < 8; t++) {
          double uz = 2.0 * pContext.random() - 1.0;
          double ph = 2.0 * Math.PI * pContext.random();
          double rr = Math.sqrt(Math.max(0.0, 1.0 - uz * uz));
          double ux = rr * Math.cos(ph), uy = rr * Math.sin(ph);
          double a = 0.0;
          if (rIn > 0.0) {
            double ri = mirror(NV + NF);
            a = boundary(ri, ux, uy, uz);
          }
          double b = Rm;
          for (int k = 0; k < NV + NF; k++) {
            double r = mirror(k);
            double rb = (mtype == 0) ? r * shapeBoundFactor() : r;
            double cu = ux * vx + uy * vy + uz * vz;
            double cc = vx * vx + vy * vy + vz * vz;
            if (cc <= rb * rb) { b = 0.0; break; }
            double disc = cu * cu - (cc - rb * rb);
            if (cu > 0.0 && disc >= 0.0) {
              double th = cu - Math.sqrt(disc);
              if (th < b) b = th;
            }
          }
          if (b <= a * 1.000001) continue;
          double tt = Math.cbrt(a * a * a + pContext.random() * (b * b * b - a * a * a));
          ox = tt * ux; oy = tt * uy; oz = tt * uz;
          slot = 1.0;
          break;
        }
      } else if (space == 0 && fill_mode == 4) {
        for (int t = 0; t < 12; t++) {
          int k = pick(pContext, false);
          if (k < 0) break;
          double r = mirror(k);
          double r1 = pContext.random(), r2 = pContext.random();
          double x, y, z;
          if (mtype == 1 || mtype == 3 || Math.abs(squareness - 1.0) < 1.0e-9) {
            double cl = Math.sqrt(vx * vx + vy * vy + vz * vz);
            double ax, ay, az, kap;
            if (cl < TINY) {
              ax = 0.0; ay = 0.0; az = 1.0;
              kap = (Rm <= 0.0 || r < Rm) ? -1.0 : 2.0;
            } else {
              ax = -vx / cl; ay = -vy / cl; az = -vz / cl;
              kap = (Rm > 0.0) ? -((Rm * Rm - cl * cl - r * r) / (2.0 * r)) / cl : -1.0;
            }
            if (kap >= 1.0) continue;
            kap = Math.max(kap, -1.0) + 1.0e-9;
            double cp = kap + (1.0 - kap) * r1;
            double sp = Math.sqrt(Math.max(0.0, 1.0 - cp * cp));
            double ps = 2.0 * Math.PI * r2;
            double hx = 0.0, hy = 0.0, hz = 1.0;
            if (Math.abs(az) > 0.9) { hx = 1.0; hz = 0.0; }
            double e1x = hy * az - hz * ay, e1y = hz * ax - hx * az, e1z = hx * ay - hy * ax;
            double el = Math.sqrt(e1x * e1x + e1y * e1y + e1z * e1z);
            e1x /= el; e1y /= el; e1z /= el;
            double e2x = ay * e1z - az * e1y, e2y = az * e1x - ax * e1z, e2z = ax * e1y - ay * e1x;
            double ux = cp * ax + sp * (Math.cos(ps) * e1x + Math.sin(ps) * e2x);
            double uy = cp * ay + sp * (Math.cos(ps) * e1y + Math.sin(ps) * e2y);
            double uz = cp * az + sp * (Math.cos(ps) * e1z + Math.sin(ps) * e2z);
            x = vx + r * ux; y = vy + r * uy; z = vz + r * uz;
          } else {
            double uz = 2.0 * r1 - 1.0;
            double ph = 2.0 * Math.PI * r2;
            double rr = Math.sqrt(Math.max(0.0, 1.0 - uz * uz));
            double ux = rr * Math.cos(ph), uy = rr * Math.sin(ph);
            double R = boundary(r, ux, uy, uz);
            x = vx + R * ux; y = vy + R * uy; z = vz + R * uz;
          }
          if (Rm > 0.0 && x * x + y * y + z * z >= Rm * Rm) continue;
          ox = x; oy = y; oz = z;
          slot = slotOf(k);
          break;
        }
      }
      if (slot < 0.0) {
        int k = pick(pContext, false);
        if (k >= 0) {
          if (space == 1) chooseCell(pContext);
          double r = mirror(k);
          double uz = 2.0 * pContext.random() - 1.0;
          double ph = 2.0 * Math.PI * pContext.random();
          double rr = Math.sqrt(Math.max(0.0, 1.0 - uz * uz));
          double ux = rr * Math.cos(ph), uy = rr * Math.sin(ph);
          double R = boundary(r, ux, uy, uz);
          double t = (fill_mode == 1) ? 1.0 : Math.cbrt(pContext.random());
          double ext = ((fill_mode <= 1) ? fill_size : 1.0) * t * R;
          ox = vx + ext * ux;
          oy = vy + ext * uy;
          oz = vz + ext * uz;
          if (space == 1) oz = Math.abs(oz);
          slot = slotOf(k);
        } else {
          slot = 1.0;
        }
      }
      if (space == 1) {
        rx = ox; ry = oy;
        wrap();
        ox = rx; oy = ry;
      }
      pVarTP.x += pAmount * sc * ox;
      pVarTP.y += pAmount * sc * oy;
      pVarTP.z += pAmount * sc * oz;
      pVarTP.doHide = (show_seeds == 0) || cutHidden(pAmount * sc * ox, pAmount * sc * oy, pAmount * sc * oz);
      if (color_mode == 2) {
        pVarTP.color = 0.0;
      } else if (color_mode == 1) {
        pVarTP.color = slot;
      }
      return;
    }

    boolean setHide = (fill > 0.0 || cutaway != 0);
    double qx = pAffineTP.x / sc, qy = pAffineTP.y / sc, qz = pAffineTP.z / sc;
    int base = NV + NF;
    int k = pick(pContext, true);
    if (k < 0) {
      identity(pAffineTP, pVarTP, pAmount, setHide);
      return;
    }
    boolean isMir = k < base + 2;
    double r = 0.0, R = 0.0, dx = 0.0, dy = 0.0, dz = 0.0, d2 = 0.0, d = 0.0;
    if (isMir) {
      if (space == 1) chooseNeighbour(pContext, qx, qy, k);
      r = mirror(k);
      dx = qx - vx; dy = qy - vy; dz = qz - vz;
      d2 = dx * dx + dy * dy + dz * dz;
      d = Math.sqrt(d2);
      R = (d > TINY) ? boundary(r, dx / d, dy / d, dz / d) : r;
    }
    if (mode == 1) {
      int tries = 0;
      while (isMir && (d <= R) && tries < 4) {
        k = pick(pContext, true);
        isMir = k < base + 2;
        if (isMir) {
          if (space == 1) chooseNeighbour(pContext, qx, qy, k);
          r = mirror(k);
          dx = qx - vx; dy = qy - vy; dz = qz - vz;
          d2 = dx * dx + dy * dy + dz * dz;
          d = Math.sqrt(d2);
          R = (d > TINY) ? boundary(r, dx / d, dy / d, dz / d) : r;
        }
        tries++;
      }
      if (isMir && d <= R) {
        identity(pAffineTP, pVarTP, pAmount, setHide);
        return;
      }
    }
    int stepKind; // 0 mirror, 1 screw, 2 translation
    if (isMir) {
      if (!(d > TINY)) {
        identity(pAffineTP, pVarTP, pAmount, setHide);
        return;
      }
      double f = R * R / d2;
      rx = vx + f * dx;
      ry = vy + f * dy;
      rz = vz + f * dz;
      stepKind = 0;
    } else if (k == base + 2 || k == base + 3) {
      if (!applyScrew(qx, qy, qz, k == base + 2)) {
        identity(pAffineTP, pVarTP, pAmount, setHide);
        return;
      }
      stepKind = 1;
    } else {
      int dir = k - base - 4;
      double tx = (dir < 2) ? per : tbx;
      double ty = (dir < 2) ? 0.0 : tby;
      double sg = ((dir & 1) == 0) ? 1.0 : -1.0;
      rx = qx + sg * tx;
      ry = qy + sg * ty;
      rz = qz;
      stepKind = 2;
    }
    if (space == 1) {
      wrap();
    }
    double fx = pAmount * sc * rx, fy = pAmount * sc * ry, fz = pAmount * sc * rz;
    pVarTP.x += fx;
    pVarTP.y += fy;
    pVarTP.z += fz;
    if (setHide) pVarTP.doHide = cutHidden(fx, fy, fz);
    if (color_mode == 1) {
      if (stepKind == 2) pVarTP.color = c0;
      else pVarTP.color = c0 * (1.0 - color_speed) + color_speed * ((stepKind == 1) ? 0.5 : slotOf(k));
    } else if (color_mode == 2) {
      pVarTP.color = (stepKind == 2) ? c0 : c0 + (1.0 - c0) * color_speed;
    }
    if (color_mode != 0) {
      if (pVarTP.color < 0.0) pVarTP.color = 0.0;
      if (pVarTP.color > 1.0) pVarTP.color = 1.0;
      pVarTP.rgbColor = false;
    }
  }

  private void identity(XYZPoint pAffineTP, XYZPoint pVarTP, double pAmount, boolean setHide) {
    pVarTP.x += pAmount * pAffineTP.x;
    pVarTP.y += pAmount * pAffineTP.y;
    pVarTP.z += pAmount * pAffineTP.z;
    if (setHide) pVarTP.doHide = cutHidden(pAmount * pAffineTP.x, pAmount * pAffineTP.y, pAmount * pAffineTP.z);
  }

  // ---------------------------------------------------------------------------------------------
  // GPU (FARender)
  // ---------------------------------------------------------------------------------------------

  @Override
  public String getGPUFunctions(FlameTransformationContext context) {
    return ""
        + "__device__ void kleinian3D_A(int i, float *x, float *y, float *z) {\n"
        + "  *x = ((i & 1) != 0) ? -1.f : 1.f; *y = ((i & 2) != 0) ? -1.f : 1.f; *z = ((i & 4) != 0) ? -1.f : 1.f;\n"
        + "}\n"
        + "__device__ void kleinian3D_B(int kk, float u, float v, float *x, float *y, float *z) {\n"
        + "  int p = kk / 4; int i = kk % 4;\n"
        + "  float su = ((i & 1) != 0) ? -u : u;\n"
        + "  float sv = ((i & 2) != 0) ? -v : v;\n"
        + "  if (p == 0) { *x = 0.f; *y = su; *z = sv; }\n"
        + "  else if (p == 1) { *x = sv; *y = 0.f; *z = su; }\n"
        + "  else { *x = su; *y = sv; *z = 0.f; }\n"
        + "}\n"
        + "__device__ void kleinian3D_axis(int k, float *x, float *y, float *z) {\n"
        + "  int ax = k / 2; float s = ((k & 1) != 0) ? -1.f : 1.f;\n"
        + "  *x = (ax == 0) ? s : 0.f; *y = (ax == 1) ? s : 0.f; *z = (ax == 2) ? s : 0.f;\n"
        + "}\n"
        + "__device__ void kleinian3D_norm(float *x, float *y, float *z) {\n"
        + "  float len = sqrtf(*x * *x + *y * *y + *z * *z);\n"
        + "  if (len > 0.f) { *x /= len; *y /= len; *z /= len; }\n"
        + "}\n"
        + "__device__ void kleinian3D_rawVertex(int arr, int k, int n, float rho, float hh, float *x, float *y, float *z) {\n"
        + "  if (arr == 1) kleinian3D_axis(k, x, y, z);\n"
        + "  else if (arr == 2) kleinian3D_A(k, x, y, z);\n"
        + "  else if (arr == 3) kleinian3D_B(k, 1.f, 1.61803398875f, x, y, z);\n"
        + "  else if (arr == 4) { if (k < 8) kleinian3D_A(k, x, y, z); else kleinian3D_B(k - 8, 0.61803398875f, 1.61803398875f, x, y, z); }\n"
        + "  else if (arr == 5) kleinian3D_B(k, 1.f, 1.f, x, y, z);\n"
        + "  else if (arr == 6) {\n"
        + "    if (k < 6) kleinian3D_axis(k, x, y, z);\n"
        + "    else {\n"
        + "      int kk = k - 6; int p = kk / 8; int i = kk % 8;\n"
        + "      float a = ((i & 1) != 0) ? -0.5f : 0.5f;\n"
        + "      float b = ((i & 2) != 0) ? -0.80901699437f : 0.80901699437f;\n"
        + "      float c = ((i & 4) != 0) ? -1.30901699437f : 1.30901699437f;\n"
        + "      if (p == 0) { *x = a; *y = b; *z = c; }\n"
        + "      else if (p == 1) { *x = c; *y = a; *z = b; }\n"
        + "      else { *x = b; *y = c; *z = a; }\n"
        + "    }\n"
        + "  }\n"
        + "  else if (arr == 7) {\n"
        + "    if (k < n) { float t = 6.28318530718f * (float) k / (float) n; *x = cosf(t); *y = sinf(t); *z = 0.f; }\n"
        + "    else { *x = 0.f; *y = 0.f; *z = (k == n) ? 1.f : -1.f; }\n"
        + "    return;\n"
        + "  }\n"
        + "  else if (arr == 8) {\n"
        + "    int kk = (k < n) ? k : k - n;\n"
        + "    float t = 6.28318530718f * (float) kk / (float) n + ((k < n) ? 0.f : 3.14159265359f / (float) n);\n"
        + "    *x = rho * cosf(t); *y = rho * sinf(t); *z = (k < n) ? hh : -hh;\n"
        + "    return;\n"
        + "  }\n"
        + "  else { int i = (k == 0) ? 0 : (k == 1) ? 3 : (k == 2) ? 5 : 6; kleinian3D_A(i, x, y, z); }\n"
        + "  kleinian3D_norm(x, y, z);\n"
        + "}\n"
        + "__device__ void kleinian3D_rawFace(int arr, int k, float *x, float *y, float *z) {\n"
        + "  if (arr == 0) { int i = (k == 0) ? 1 : (k == 1) ? 2 : (k == 2) ? 4 : 7; kleinian3D_A(i, x, y, z); }\n"
        + "  else if (arr == 1) kleinian3D_A(k, x, y, z);\n"
        + "  else if (arr == 2) kleinian3D_axis(k, x, y, z);\n"
        + "  else if (arr == 3) { if (k < 8) kleinian3D_A(k, x, y, z); else kleinian3D_B(k - 8, 1.61803398875f, 0.61803398875f, x, y, z); }\n"
        + "  else kleinian3D_B(k, 1.61803398875f, 1.f, x, y, z);\n"
        + "  kleinian3D_norm(x, y, z);\n"
        + "}\n"
        + "__device__ int kleinian3D_alt(int arr, int k, int n) {\n"
        + "  if (arr == 2) return __popc(k) & 1;\n"
        + "  if (arr == 4) return (k < 8) ? 1 : 0;\n"
        + "  if (arr == 6) return (k < 6) ? 1 : 0;\n"
        + "  if (arr == 8) return (k >= n) ? 1 : 0;\n"
        + "  return k & 1;\n"
        + "}\n"
        + "__device__ float kleinian3D_mirror(int k, int hs, int arr, int n, int NV, int NF, float rGen, float alt, float rPole, float poleD,\n"
        + "    float rho, float hh, float dF, float RF, float rIn, float rOut, float stretch, float cr, float sr, float ct, float st,\n"
        + "    float dualX, float dualY, float hsOx, float hsOy, float *cx, float *cy, float *cz, int *mtype) {\n"
        + "  float x, y, z, r;\n"
        + "  if (hs) {\n"
        + "    *cz = 0.f;\n"
        + "    if (k == 0) { *mtype = 0; *cx = hsOx; *cy = hsOy; return rGen; }\n"
        + "    if (k == 1) { *mtype = 2; *cx = dualX + hsOx; *cy = dualY + hsOy; return rIn; }\n"
        + "    *mtype = 3; *cx = 0.f; *cy = 0.f; return 0.f;\n"
        + "  }\n"
        + "  if (k < NV) {\n"
        + "    *mtype = 0;\n"
        + "    kleinian3D_rawVertex(arr, k, n, rho, hh, &x, &y, &z);\n"
        + "    if (arr == 7 && k >= n) { z *= poleD; r = rPole; }\n"
        + "    else r = (kleinian3D_alt(arr, k, n) == 1) ? rGen * alt : rGen;\n"
        + "  } else if (k < NV + NF) {\n"
        + "    *mtype = 1;\n"
        + "    kleinian3D_rawFace(arr, k - NV, &x, &y, &z);\n"
        + "    x *= dF; y *= dF; z *= dF;\n"
        + "    r = RF;\n"
        + "  } else {\n"
        + "    *cx = 0.f; *cy = 0.f; *cz = 0.f;\n"
        + "    if (k == NV + NF) { *mtype = 2; return rIn; }\n"
        + "    *mtype = 3; return rOut;\n"
        + "  }\n"
        + "  z *= stretch;\n"
        + "  *cx = cr * x - sr * ct * y + sr * st * z;\n"
        + "  *cy = sr * x + cr * ct * y - cr * st * z;\n"
        + "  *cz = st * y + ct * z;\n"
        + "  return r;\n"
        + "}\n"
        + "__device__ float kleinian3D_shape(float r, float e, int align, float dx, float dy, float dz, float nx, float ny, float nz) {\n"
        + "  if (fabsf(e - 1.f) < 1.0e-6f) return r;\n"
        + "  float lx = dx, ly = dy, lz = dz;\n"
        + "  if (align == 1 && (nx * nx + ny * ny + nz * nz) > 1.0e-6f) {\n"
        + "    float nl = sqrtf(nx * nx + ny * ny + nz * nz);\n"
        + "    nx /= nl; ny /= nl; nz /= nl;\n"
        + "    float hx = 0.f, hy = 0.f, hz = 1.f;\n"
        + "    if (fabsf(nz) > 0.9f) { hx = 1.f; hz = 0.f; }\n"
        + "    float ux = hy * nz - hz * ny, uy = hz * nx - hx * nz, uz = hx * ny - hy * nx;\n"
        + "    float ul = sqrtf(ux * ux + uy * uy + uz * uz);\n"
        + "    ux /= ul; uy /= ul; uz /= ul;\n"
        + "    float wx = ny * uz - nz * uy, wy = nz * ux - nx * uz, wz = nx * uy - ny * ux;\n"
        + "    lx = dx * ux + dy * uy + dz * uz;\n"
        + "    ly = dx * wx + dy * wy + dz * wz;\n"
        + "    lz = dx * nx + dy * ny + dz * nz;\n"
        + "  }\n"
        + "  float p = 2.f / fmaxf(fabsf(e), 1.0e-3f);\n"
        + "  float ax = fabsf(lx), ay = fabsf(ly), az = fabsf(lz);\n"
        + "  float m = fmaxf(ax, fmaxf(ay, az));\n"
        + "  if (!(m > 0.f)) return r;\n"
        + "  ax /= m; ay /= m; az /= m;\n"
        + "  float F = powf(ax, p) + powf(ay, p) + powf(az, p);\n"
        + "  return r / m * powf(F, -1.f / p);\n"
        + "}\n"
        + "__device__ float kleinian3D_boundary(int hs, int mtype, float r, float e, int align, float dx, float dy, float dz, float cx, float cy, float cz) {\n"
        + "  if (mtype == 1 || mtype == 3) return r;\n"
        + "  if (hs) return kleinian3D_shape(r, e, align, dx, dy, dz, 0.f, 0.f, 0.f);\n"
        + "  return kleinian3D_shape(r, e, align, dx, dy, dz, cx, cy, cz);\n"
        + "}\n"
        + "__device__ int kleinian3D_cut(int cut, float off, float x, float y, float z) {\n"
        + "  if (cut == 0) return 0;\n"
        + "  float c = (cut == 1) ? x : (cut == 2) ? y : z;\n"
        + "  return c > off;\n"
        + "}\n"
        + "__device__ int kleinian3D_pick(float rnd, int base, float innerW, float outerW, float screwW, float transW, int nDir, int withAll) {\n"
        + "  float W = (float) base + innerW + (withAll ? outerW + screwW + transW : 0.f);\n"
        + "  if (!(W > 0.f)) return -1;\n"
        + "  float t = rnd * W;\n"
        + "  int k = (int) t;\n"
        + "  if (k < base) return k;\n"
        + "  float x = t - (float) base;\n"
        + "  if (innerW > 0.f && x < innerW) return base;\n"
        + "  x -= innerW;\n"
        + "  if (withAll) {\n"
        + "    if (outerW > 0.f && x < outerW) return base + 1;\n"
        + "    x -= outerW;\n"
        + "    if (screwW > 0.f && x < screwW) return (x < 0.5f * screwW) ? base + 2 : base + 3;\n"
        + "    x -= screwW;\n"
        + "    if (transW > 0.f && x < transW) {\n"
        + "      int d = (int) (x / transW * (float) nDir);\n"
        + "      if (d >= nDir) d = nDir - 1;\n"
        + "      if (d < 0) d = 0;\n"
        + "      return base + 4 + d;\n"
        + "    }\n"
        + "    if (outerW > 0.f) return base + 1;\n"
        + "  }\n"
        + "  if (innerW > 0.f) return base;\n"
        + "  return base - 1;\n"
        + "}\n"
        + "__device__ int kleinian3D_insideHS(float x, float y, float z, int lattice, float per, float tbx, float tby, float rGen, float rIn,\n"
        + "    float dualX, float dualY, float e, int align) {\n"
        + "  float v = (lattice == 0) ? 0.f : y / tby;\n"
        + "  float u = (x - v * tbx) / per;\n"
        + "  float u0 = floorf(u), v0 = floorf(v);\n"
        + "  int nv = (lattice == 0) ? 1 : 2;\n"
        + "  int cnt = (rIn > 0.f) ? 2 : 1;\n"
        + "  for (int j = 0; j < cnt; j++) {\n"
        + "    float r = (j == 0) ? rGen : rIn;\n"
        + "    float ox = (j == 0) ? 0.f : dualX, oy = (j == 0) ? 0.f : dualY;\n"
        + "    int mt = (j == 0) ? 0 : 2;\n"
        + "    for (int a = 0; a < 2; a++) {\n"
        + "      for (int b = 0; b < nv; b++) {\n"
        + "        float uu = u0 + (float) a, vv = (lattice == 0) ? 0.f : v0 + (float) b;\n"
        + "        float cx = ox + uu * per + vv * tbx, cy = oy + vv * tby;\n"
        + "        float dx = x - cx, dy = y - cy, dz = z;\n"
        + "        float d = sqrtf(dx * dx + dy * dy + dz * dz);\n"
        + "        if (d < 1.0e-12f) return 1;\n"
        + "        if (d < kleinian3D_boundary(1, mt, r, e, align, dx / d, dy / d, dz / d, 0.f, 0.f, 0.f)) return 1;\n"
        + "      }\n"
        + "    }\n"
        + "  }\n"
        + "  return 0;\n"
        + "}\n"
        + "__device__ void kleinian3D_neighbour(float rnd, float x, float y, int k, int lattice, float per, float tbx, float tby, float dualX, float dualY, float *ox, float *oy) {\n"
        + "  float bx = (k == 0) ? 0.f : dualX, by = (k == 0) ? 0.f : dualY;\n"
        + "  float xx = x - bx, yy = y - by;\n"
        + "  float v = (lattice == 0) ? 0.f : yy / tby;\n"
        + "  float u = (xx - v * tbx) / per;\n"
        + "  float un = floorf(u + 0.5f), vn = (lattice == 0) ? 0.f : floorf(v + 0.5f);\n"
        + "  int m = (lattice == 0) ? 3 : 9;\n"
        + "  int idx = (int) (rnd * (float) m);\n"
        + "  if (idx >= m) idx = m - 1;\n"
        + "  float du = un + (float) (idx % 3) - 1.f;\n"
        + "  float dv = (lattice == 0) ? 0.f : vn + (float) (idx / 3) - 1.f;\n"
        + "  *ox = du * per + dv * tbx;\n"
        + "  *oy = dv * tby;\n"
        + "}\n"
        + "__device__ void kleinian3D_cell(float r1, float r2, int lattice, float per, float tbx, float tby, int tiles, float *ox, float *oy) {\n"
        + "  float T = (float) max(1, tiles);\n"
        + "  float cu = floorf(r1 * T);\n"
        + "  float cv = floorf(r2 * T);\n"
        + "  if (lattice == 0) cv = 0.f;\n"
        + "  *ox = cu * per + cv * tbx;\n"
        + "  *oy = cv * tby;\n"
        + "}\n"
        + "__device__ void kleinian3D_wrap(float *x, float *y, int lattice, float per, float tbx, float tby, int tiles) {\n"
        + "  float T = (float) max(1, tiles);\n"
        + "  float v = (lattice == 0) ? 0.f : *y / tby;\n"
        + "  float u = (*x - v * tbx) / per;\n"
        + "  u -= T * floorf(u / T + 0.5f);\n"
        + "  if (lattice != 0) {\n"
        + "    v -= T * floorf(v / T + 0.5f);\n"
        + "    *x = u * per + v * tbx;\n"
        + "    *y = v * tby;\n"
        + "  } else {\n"
        + "    *x = u * per;\n"
        + "  }\n"
        + "}\n"
        + "__device__ int kleinian3D_screw(float x, float y, float z, int fwd, int hs, float sK, float sCos, float sSinF, float sax, float say, float saz,\n"
        + "    float sR0, float *rx, float *ry, float *rz) {\n"
        + "  float k = fwd ? sK : 1.f / sK;\n"
        + "  float s = fwd ? sSinF : -sSinF;\n"
        + "  if (hs) {\n"
        + "    *rx = k * (sCos * x - s * y);\n"
        + "    *ry = k * (s * x + sCos * y);\n"
        + "    *rz = k * z;\n"
        + "    return 1;\n"
        + "  }\n"
        + "  float bx = -sR0 * sax, by = -sR0 * say, bz = -sR0 * saz;\n"
        + "  float rho2 = 4.f * sR0 * sR0;\n"
        + "  float off = rho2 / (2.f * sR0);\n"
        + "  float px = x - bx, py = y - by, pz = z - bz;\n"
        + "  float pp = px * px + py * py + pz * pz;\n"
        + "  if (pp < 1.0e-12f) { *rx = bx; *ry = by; *rz = bz; return 1; }\n"
        + "  float qx = rho2 * px / pp - off * sax;\n"
        + "  float qy = rho2 * py / pp - off * say;\n"
        + "  float qz = rho2 * pz / pp - off * saz;\n"
        + "  float dot = qx * sax + qy * say + qz * saz;\n"
        + "  float cxp = say * qz - saz * qy, cyp = saz * qx - sax * qz, czp = sax * qy - say * qx;\n"
        + "  float wx = k * (qx * sCos + cxp * s + sax * dot * (1.f - sCos)) + off * sax;\n"
        + "  float wy = k * (qy * sCos + cyp * s + say * dot * (1.f - sCos)) + off * say;\n"
        + "  float wz = k * (qz * sCos + czp * s + saz * dot * (1.f - sCos)) + off * saz;\n"
        + "  float ww = wx * wx + wy * wy + wz * wz;\n"
        + "  if (ww < 1.0e-12f) return 0;\n"
        + "  *rx = bx + rho2 * wx / ww;\n"
        + "  *ry = by + rho2 * wy / ww;\n"
        + "  *rz = bz + rho2 * wz / ww;\n"
        + "  return 1;\n"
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
        sb.append("float __kleinian3D_").append(ALL_PARAMS[i]).append(" = ").append(Double.toString(v)).append("f;\n");
      }
    }
    return sb.toString();
  }

  private String gpuBody() {
    String M = "kl3_hs, kl3_arr, kl3_n, kl3_NV, kl3_NF, kl3_rGen, __kleinian3D_alternate, kl3_rPole, kl3_poleD, kl3_rho, kl3_hh, kl3_dF, kl3_RF, kl3_rIn, kl3_rOut, __kleinian3D_stretch, kl3_cr, kl3_sr, kl3_ct, kl3_st, kl3_dualX, kl3_dualY, kl3_hsOx, kl3_hsOy, &kl3_vx, &kl3_vy, &kl3_vz, &kl3_mt";
    String P = "kl3_base, kl3_innerW, kl3_outerW, kl3_screwW, kl3_transW, kl3_nDir";
    return ""
        + "int kl3_hs = ((int) __kleinian3D_space == 1);\n"
        + "int kl3_arr = min(max((int) __kleinian3D_arrangement, 0), 8);\n"
        + "int kl3_n = min(max((int) __kleinian3D_n, 3), 48);\n"
        + "int kl3_lat = min(max((int) __kleinian3D_lattice, 0), 2);\n"
        + "int kl3_tiles = max((int) __kleinian3D_tiles, 1);\n"
        + "float kl3_rho = 1.f, kl3_hh = 0.f, kl3_tan = 0.f;\n"
        + "float kl3_poleD = 0.f, kl3_rPole = 0.f;\n"
        + "float kl3_rGen, kl3_Rm = 0.f, kl3_dF = 0.f, kl3_RF = 0.f, kl3_rIn = 0.f, kl3_rOut = 0.f, kl3_innerW = 0.f, kl3_outerW = 0.f, kl3_transW = 0.f, kl3_bound;\n"
        + "int kl3_NV, kl3_NF, kl3_nDir = 2;\n"
        + "float kl3_per = 1.f, kl3_tbx = 0.f, kl3_tby = 1.f, kl3_dualX = 0.5f, kl3_dualY = 0.5f;\n"
        + "if (kl3_hs) {\n"
        + "  kl3_per = (fabsf(__kleinian3D_period) > 1.0e-6f) ? fabsf(__kleinian3D_period) : 1.0e-6f;\n"
        + "  kl3_rGen = fmaxf(__kleinian3D_radius, 1.0e-3f) * 0.5f * kl3_per;\n"
        + "  float kl3_dd;\n"
        + "  if (kl3_lat == 0) { kl3_tbx = 0.f; kl3_tby = 0.f; kl3_dualX = 0.5f * kl3_per; kl3_dualY = 0.f; kl3_dd = 0.5f * kl3_per; }\n"
        + "  else if (kl3_lat == 2) { kl3_tbx = 0.5f * kl3_per; kl3_tby = kl3_per * 0.86602540378f; kl3_dualX = 0.5f * kl3_per; kl3_dualY = kl3_per * 0.28867513459f; kl3_dd = kl3_per * 0.57735026919f; }\n"
        + "  else { kl3_tbx = 0.f; kl3_tby = kl3_per; kl3_dualX = 0.5f * kl3_per; kl3_dualY = 0.5f * kl3_per; kl3_dd = kl3_per * 0.70710678119f; }\n"
        + "  kl3_NV = 1; kl3_NF = 0;\n"
        + "  float kl3_dt = kl3_dd - kl3_rGen;\n"
        + "  kl3_rIn = (__kleinian3D_inner > 0.f && kl3_dt > 0.f) ? __kleinian3D_inner_radius * kl3_dt : 0.f;\n"
        + "  if (kl3_rIn < 1.0e-3f * kl3_per) kl3_rIn = 0.f;\n"
        + "  kl3_innerW = (kl3_rIn > 0.f) ? __kleinian3D_inner : 0.f;\n"
        + "  kl3_transW = (__kleinian3D_translate > 0.f) ? __kleinian3D_translate : 0.f;\n"
        + "  kl3_nDir = (kl3_lat == 0) ? 2 : 4;\n"
        + "  kl3_bound = kl3_per;\n"
        + "} else {\n"
        + "  if (kl3_arr == 1) kl3_tan = 0.70710678119f;\n"
        + "  else if (kl3_arr == 2) kl3_tan = 0.57735026919f;\n"
        + "  else if (kl3_arr == 3) kl3_tan = 0.52573111212f;\n"
        + "  else if (kl3_arr == 4) kl3_tan = 0.35682208977f;\n"
        + "  else if (kl3_arr == 5) kl3_tan = 0.5f;\n"
        + "  else if (kl3_arr == 6) kl3_tan = 0.30901699437f;\n"
        + "  else if (kl3_arr == 7) kl3_tan = sinf(3.14159265359f / (float) kl3_n);\n"
        + "  else if (kl3_arr == 8) {\n"
        + "    float kl3_kq = (cosf(3.14159265359f / (float) kl3_n) - cosf(6.28318530718f / (float) kl3_n)) / 2.f;\n"
        + "    kl3_hh = fminf(0.999f, fabsf(__kleinian3D_height) * sqrtf(kl3_kq / (1.f + kl3_kq)));\n"
        + "    kl3_rho = sqrtf(1.f - kl3_hh * kl3_hh);\n"
        + "    float kl3_inRing = kl3_rho * sinf(3.14159265359f / (float) kl3_n);\n"
        + "    float kl3_cross = 0.5f * sqrtf(2.f * kl3_rho * kl3_rho * (1.f - cosf(3.14159265359f / (float) kl3_n)) + 4.f * kl3_hh * kl3_hh);\n"
        + "    kl3_tan = fminf(kl3_inRing, kl3_cross);\n"
        + "  }\n"
        + "  else kl3_tan = 0.81649658093f;\n"
        + "  kl3_rGen = fmaxf(__kleinian3D_radius, 1.0e-3f) * kl3_tan;\n"
        + "  if (kl3_arr == 7 && __kleinian3D_poles > 0.f) {\n"
        + "    float kl3_rp = sqrtf(1.f + __kleinian3D_poles * __kleinian3D_poles) - kl3_rGen;\n"
        + "    if (kl3_rp > 1.0e-3f) { kl3_poleD = __kleinian3D_poles; kl3_rPole = kl3_rp; }\n"
        + "  }\n"
        + "  int kl3_nVert = (kl3_arr == 1) ? 6 : (kl3_arr == 2) ? 8 : (kl3_arr == 3) ? 12 : (kl3_arr == 4) ? 20 : (kl3_arr == 5) ? 12 : (kl3_arr == 6) ? 30\n"
        + "      : (kl3_arr == 7) ? kl3_n + ((kl3_rPole > 0.f) ? 2 : 0) : (kl3_arr == 8) ? 2 * kl3_n : 4;\n"
        + "  kl3_Rm = (kl3_rGen < 0.999f) ? sqrtf(1.f - kl3_rGen * kl3_rGen) : 0.f;\n"
        + "  int kl3_nFace = (kl3_arr == 0) ? 4 : (kl3_arr == 1) ? 8 : (kl3_arr == 2) ? 6 : (kl3_arr == 3) ? 20 : (kl3_arr == 4) ? 12 : 0;\n"
        + "  int kl3_faces = (kl3_nFace > 0 && kl3_Rm > 0.f);\n"
        + "  if (kl3_faces) {\n"
        + "    float kl3_fvc = (kl3_arr == 0) ? (1.f / 3.f) : (kl3_arr <= 2) ? 0.57735026919f : 0.79465447229f;\n"
        + "    kl3_dF = kl3_Rm * kl3_Rm / kl3_fvc;\n"
        + "    kl3_faces = kl3_dF > kl3_Rm * 1.000001f;\n"
        + "    kl3_RF = kl3_faces ? sqrtf(kl3_dF * kl3_dF - kl3_Rm * kl3_Rm) : 0.f;\n"
        + "  }\n"
        + "  int kl3_mir = (int) __kleinian3D_mirrors;\n"
        + "  kl3_NV = (kl3_mir == 1 && kl3_faces) ? 0 : kl3_nVert;\n"
        + "  kl3_NF = (kl3_mir != 0 && kl3_faces) ? kl3_nFace : 0;\n"
        + "  float kl3_inT = 1.f - kl3_rGen;\n"
        + "  kl3_rIn = (__kleinian3D_inner > 0.f && kl3_inT > 0.f) ? __kleinian3D_inner_radius * kl3_inT : 0.f;\n"
        + "  if (kl3_rIn < 1.0e-3f) kl3_rIn = 0.f;\n"
        + "  kl3_innerW = (kl3_rIn > 0.f) ? __kleinian3D_inner : 0.f;\n"
        + "  kl3_rOut = (__kleinian3D_outer > 0.f) ? fabsf(__kleinian3D_outer_radius) * (1.f + kl3_rGen) : 0.f;\n"
        + "  kl3_outerW = (kl3_rOut > 0.f) ? __kleinian3D_outer : 0.f;\n"
        + "  float kl3_maxR = fmaxf(kl3_rGen, fmaxf(kl3_rGen * fabsf(__kleinian3D_alternate), kl3_rPole));\n"
        + "  kl3_bound = fmaxf(1.f, fabsf(__kleinian3D_stretch)) * fmaxf(1.f, kl3_poleD) + kl3_maxR;\n"
        + "}\n"
        + "int kl3_base = kl3_NV + kl3_NF;\n"
        + "float kl3_screwW = (__kleinian3D_screw > 0.f) ? __kleinian3D_screw : 0.f;\n"
        + "float kl3_sK = fmaxf(fabsf(__kleinian3D_screw_scale), 1.0e-6f);\n"
        + "float kl3_sCos = cosf(3.14159265359f * __kleinian3D_screw_angle), kl3_sSin = sinf(3.14159265359f * __kleinian3D_screw_angle);\n"
        + "float kl3_stl = 3.14159265359f * __kleinian3D_screw_tilt, kl3_stu = 3.14159265359f * __kleinian3D_screw_turn;\n"
        + "float kl3_sax = sinf(kl3_stu) * sinf(kl3_stl), kl3_say = -cosf(kl3_stu) * sinf(kl3_stl), kl3_saz = cosf(kl3_stl);\n"
        + "float kl3_sR0 = (kl3_Rm > 0.f) ? kl3_Rm : 1.f;\n"
        + "float kl3_cr = cosf(3.14159265359f * __kleinian3D_rotation), kl3_sr = sinf(3.14159265359f * __kleinian3D_rotation);\n"
        + "float kl3_ct = cosf(3.14159265359f * __kleinian3D_tilt), kl3_st = sinf(3.14159265359f * __kleinian3D_tilt);\n"
        + "float kl3_sc = (fabsf(__kleinian3D_scale) > 1.0e-12f) ? __kleinian3D_scale : 1.0e-12f;\n"
        + "float kl3_e = __kleinian3D_squareness;\n"
        + "int kl3_align = (int) __kleinian3D_align;\n"
        + "int kl3_cmode = (int) __kleinian3D_color_mode;\n"
        + "int kl3_fmode = (int) __kleinian3D_fill_mode;\n"
        + "int kl3_cut = (int) __kleinian3D_cutaway;\n"
        + "float kl3_cs = __kleinian3D_color_speed;\n"
        + "float kl3_c0 = __pal;\n"
        + "float kl3_vx, kl3_vy, kl3_vz; int kl3_mt;\n"
        + "float kl3_rx = 0.f, kl3_ry = 0.f, kl3_rz = 0.f;\n"
        + "float kl3_hsOx = 0.f, kl3_hsOy = 0.f;\n"
        + "if (__kleinian3D_fill > 0.f && RANDFLOAT() < __kleinian3D_fill) {\n"
        + "  float kl3_ox = 0.f, kl3_oy = 0.f, kl3_oz = 0.f;\n"
        + "  float kl3_slot = -1.f;\n"
        + "  if (kl3_hs && (kl3_fmode == 2 || kl3_fmode == 3)) {\n"
        + "    float kl3_T = (float) kl3_tiles;\n"
        + "    for (int kl3_t = 0; kl3_t < 24; kl3_t++) {\n"
        + "      float kl3_u = RANDFLOAT() * kl3_T;\n"
        + "      float kl3_v = RANDFLOAT() * ((kl3_lat == 0) ? 1.f : kl3_T);\n"
        + "      float kl3_z = RANDFLOAT() * kl3_per;\n"
        + "      float kl3_x, kl3_y;\n"
        + "      if (kl3_lat == 0) { kl3_x = kl3_u * kl3_per; kl3_y = (2.f * kl3_v - 1.f) * kl3_per; }\n"
        + "      else { kl3_x = kl3_u * kl3_per + kl3_v * kl3_tbx; kl3_y = kl3_v * kl3_tby; }\n"
        + "      if (kleinian3D_insideHS(kl3_x, kl3_y, kl3_z, kl3_lat, kl3_per, kl3_tbx, kl3_tby, kl3_rGen, kl3_rIn, kl3_dualX, kl3_dualY, kl3_e, kl3_align)) continue;\n"
        + "      kl3_ox = kl3_x; kl3_oy = kl3_y; kl3_oz = kl3_z;\n"
        + "      kl3_slot = 1.f;\n"
        + "      break;\n"
        + "    }\n"
        + "  } else if (kl3_hs && kl3_fmode == 4) {\n"
        + "    int kl3_k = kleinian3D_pick(RANDFLOAT(), " + P + ", 0);\n"
        + "    if (kl3_k >= 0) {\n"
        + "      { float kl3_c1 = RANDFLOAT(); float kl3_c2 = RANDFLOAT(); kleinian3D_cell(kl3_c1, kl3_c2, kl3_lat, kl3_per, kl3_tbx, kl3_tby, kl3_tiles, &kl3_hsOx, &kl3_hsOy); }\n"
        + "      float kl3_r = kleinian3D_mirror(kl3_k, " + M + ");\n"
        + "      float kl3_uz = RANDFLOAT();\n"
        + "      float kl3_ph = 6.28318530718f * RANDFLOAT();\n"
        + "      float kl3_rr = sqrtf(fmaxf(0.f, 1.f - kl3_uz * kl3_uz));\n"
        + "      float kl3_ux = kl3_rr * cosf(kl3_ph), kl3_uy = kl3_rr * sinf(kl3_ph);\n"
        + "      float kl3_R = kleinian3D_boundary(kl3_hs, kl3_mt, kl3_r, kl3_e, kl3_align, kl3_ux, kl3_uy, kl3_uz, kl3_vx, kl3_vy, kl3_vz);\n"
        + "      kl3_ox = kl3_vx + kl3_R * kl3_ux; kl3_oy = kl3_vy + kl3_R * kl3_uy; kl3_oz = kl3_vz + kl3_R * kl3_uz;\n"
        + "      kl3_slot = (kl3_k >= kl3_base) ? ((kl3_k == kl3_base) ? 1.f : 0.f) : (float) kl3_k / (float) max(kl3_base - 1, 1);\n"
        + "    }\n"
        + "  } else if (!kl3_hs && kl3_fmode == 2) {\n"
        + "    int kl3_cnt = kl3_base + ((kl3_rIn > 0.f) ? 1 : 0);\n"
        + "    for (int kl3_t = 0; kl3_t < 24; kl3_t++) {\n"
        + "      float kl3_x = (2.f * RANDFLOAT() - 1.f) * kl3_bound;\n"
        + "      float kl3_y = (2.f * RANDFLOAT() - 1.f) * kl3_bound;\n"
        + "      float kl3_z = (2.f * RANDFLOAT() - 1.f) * kl3_bound;\n"
        + "      if (kl3_x * kl3_x + kl3_y * kl3_y + kl3_z * kl3_z >= kl3_bound * kl3_bound) continue;\n"
        + "      int kl3_in = 0;\n"
        + "      for (int kl3_j = 0; kl3_j < kl3_cnt; kl3_j++) {\n"
        + "        float kl3_r = kleinian3D_mirror(kl3_j, " + M + ");\n"
        + "        float kl3_dx = kl3_x - kl3_vx, kl3_dy = kl3_y - kl3_vy, kl3_dz = kl3_z - kl3_vz;\n"
        + "        float kl3_d = sqrtf(kl3_dx * kl3_dx + kl3_dy * kl3_dy + kl3_dz * kl3_dz);\n"
        + "        if (kl3_d < 1.0e-12f) { kl3_in = 1; break; }\n"
        + "        if (kl3_d < kleinian3D_boundary(kl3_hs, kl3_mt, kl3_r, kl3_e, kl3_align, kl3_dx / kl3_d, kl3_dy / kl3_d, kl3_dz / kl3_d, kl3_vx, kl3_vy, kl3_vz)) { kl3_in = 1; break; }\n"
        + "      }\n"
        + "      if (kl3_in) continue;\n"
        + "      kl3_ox = kl3_x; kl3_oy = kl3_y; kl3_oz = kl3_z;\n"
        + "      kl3_slot = 1.f;\n"
        + "      break;\n"
        + "    }\n"
        + "  } else if (!kl3_hs && kl3_fmode == 3 && kl3_Rm > 0.f) {\n"
        + "    float kl3_sbf = (fabsf(kl3_e - 1.f) < 1.0e-6f || fabsf(kl3_e) >= 1.f) ? 1.f : powf(3.f, 0.5f - fmaxf(fabsf(kl3_e), 1.0e-3f) / 2.f);\n"
        + "    for (int kl3_t = 0; kl3_t < 8; kl3_t++) {\n"
        + "      float kl3_uz = 2.f * RANDFLOAT() - 1.f;\n"
        + "      float kl3_ph = 6.28318530718f * RANDFLOAT();\n"
        + "      float kl3_rr = sqrtf(fmaxf(0.f, 1.f - kl3_uz * kl3_uz));\n"
        + "      float kl3_ux = kl3_rr * cosf(kl3_ph), kl3_uy = kl3_rr * sinf(kl3_ph);\n"
        + "      float kl3_a = 0.f;\n"
        + "      if (kl3_rIn > 0.f) {\n"
        + "        float kl3_ri = kleinian3D_mirror(kl3_base, " + M + ");\n"
        + "        kl3_a = kleinian3D_boundary(kl3_hs, kl3_mt, kl3_ri, kl3_e, kl3_align, kl3_ux, kl3_uy, kl3_uz, kl3_vx, kl3_vy, kl3_vz);\n"
        + "      }\n"
        + "      float kl3_b = kl3_Rm;\n"
        + "      for (int kl3_j = 0; kl3_j < kl3_base; kl3_j++) {\n"
        + "        float kl3_r = kleinian3D_mirror(kl3_j, " + M + ");\n"
        + "        float kl3_rb = (kl3_mt == 0) ? kl3_r * kl3_sbf : kl3_r;\n"
        + "        float kl3_cu = kl3_ux * kl3_vx + kl3_uy * kl3_vy + kl3_uz * kl3_vz;\n"
        + "        float kl3_cc = kl3_vx * kl3_vx + kl3_vy * kl3_vy + kl3_vz * kl3_vz;\n"
        + "        if (kl3_cc <= kl3_rb * kl3_rb) { kl3_b = 0.f; break; }\n"
        + "        float kl3_disc = kl3_cu * kl3_cu - (kl3_cc - kl3_rb * kl3_rb);\n"
        + "        if (kl3_cu > 0.f && kl3_disc >= 0.f) { float kl3_th = kl3_cu - sqrtf(kl3_disc); if (kl3_th < kl3_b) kl3_b = kl3_th; }\n"
        + "      }\n"
        + "      if (kl3_b <= kl3_a * 1.000001f) continue;\n"
        + "      float kl3_tt = cbrtf(kl3_a * kl3_a * kl3_a + RANDFLOAT() * (kl3_b * kl3_b * kl3_b - kl3_a * kl3_a * kl3_a));\n"
        + "      kl3_ox = kl3_tt * kl3_ux; kl3_oy = kl3_tt * kl3_uy; kl3_oz = kl3_tt * kl3_uz;\n"
        + "      kl3_slot = 1.f;\n"
        + "      break;\n"
        + "    }\n"
        + "  } else if (!kl3_hs && kl3_fmode == 4) {\n"
        + "    for (int kl3_t = 0; kl3_t < 12; kl3_t++) {\n"
        + "      int kl3_k = kleinian3D_pick(RANDFLOAT(), " + P + ", 0);\n"
        + "      if (kl3_k < 0) break;\n"
        + "      float kl3_r = kleinian3D_mirror(kl3_k, " + M + ");\n"
        + "      float kl3_r1 = RANDFLOAT(), kl3_r2 = RANDFLOAT();\n"
        + "      float kl3_x, kl3_y, kl3_z;\n"
        + "      if (kl3_mt == 1 || kl3_mt == 3 || fabsf(kl3_e - 1.f) < 1.0e-6f) {\n"
        + "        float kl3_cl = sqrtf(kl3_vx * kl3_vx + kl3_vy * kl3_vy + kl3_vz * kl3_vz);\n"
        + "        float kl3_ax, kl3_ay, kl3_az, kl3_kap;\n"
        + "        if (kl3_cl < 1.0e-12f) { kl3_ax = 0.f; kl3_ay = 0.f; kl3_az = 1.f; kl3_kap = (kl3_Rm <= 0.f || kl3_r < kl3_Rm) ? -1.f : 2.f; }\n"
        + "        else { kl3_ax = -kl3_vx / kl3_cl; kl3_ay = -kl3_vy / kl3_cl; kl3_az = -kl3_vz / kl3_cl;\n"
        + "          kl3_kap = (kl3_Rm > 0.f) ? -((kl3_Rm * kl3_Rm - kl3_cl * kl3_cl - kl3_r * kl3_r) / (2.f * kl3_r)) / kl3_cl : -1.f; }\n"
        + "        if (kl3_kap >= 1.f) continue;\n"
        + "        kl3_kap = fmaxf(kl3_kap, -1.f) + 1.0e-6f;\n"
        + "        float kl3_cp = kl3_kap + (1.f - kl3_kap) * kl3_r1;\n"
        + "        float kl3_sp = sqrtf(fmaxf(0.f, 1.f - kl3_cp * kl3_cp));\n"
        + "        float kl3_ps = 6.28318530718f * kl3_r2;\n"
        + "        float kl3_hx = 0.f, kl3_hy = 0.f, kl3_hz = 1.f;\n"
        + "        if (fabsf(kl3_az) > 0.9f) { kl3_hx = 1.f; kl3_hz = 0.f; }\n"
        + "        float kl3_e1x = kl3_hy * kl3_az - kl3_hz * kl3_ay, kl3_e1y = kl3_hz * kl3_ax - kl3_hx * kl3_az, kl3_e1z = kl3_hx * kl3_ay - kl3_hy * kl3_ax;\n"
        + "        float kl3_el = sqrtf(kl3_e1x * kl3_e1x + kl3_e1y * kl3_e1y + kl3_e1z * kl3_e1z);\n"
        + "        kl3_e1x /= kl3_el; kl3_e1y /= kl3_el; kl3_e1z /= kl3_el;\n"
        + "        float kl3_e2x = kl3_ay * kl3_e1z - kl3_az * kl3_e1y, kl3_e2y = kl3_az * kl3_e1x - kl3_ax * kl3_e1z, kl3_e2z = kl3_ax * kl3_e1y - kl3_ay * kl3_e1x;\n"
        + "        float kl3_ux = kl3_cp * kl3_ax + kl3_sp * (cosf(kl3_ps) * kl3_e1x + sinf(kl3_ps) * kl3_e2x);\n"
        + "        float kl3_uy = kl3_cp * kl3_ay + kl3_sp * (cosf(kl3_ps) * kl3_e1y + sinf(kl3_ps) * kl3_e2y);\n"
        + "        float kl3_uz = kl3_cp * kl3_az + kl3_sp * (cosf(kl3_ps) * kl3_e1z + sinf(kl3_ps) * kl3_e2z);\n"
        + "        kl3_x = kl3_vx + kl3_r * kl3_ux; kl3_y = kl3_vy + kl3_r * kl3_uy; kl3_z = kl3_vz + kl3_r * kl3_uz;\n"
        + "      } else {\n"
        + "        float kl3_uz = 2.f * kl3_r1 - 1.f;\n"
        + "        float kl3_ph = 6.28318530718f * kl3_r2;\n"
        + "        float kl3_rr = sqrtf(fmaxf(0.f, 1.f - kl3_uz * kl3_uz));\n"
        + "        float kl3_ux = kl3_rr * cosf(kl3_ph), kl3_uy = kl3_rr * sinf(kl3_ph);\n"
        + "        float kl3_R = kleinian3D_boundary(kl3_hs, kl3_mt, kl3_r, kl3_e, kl3_align, kl3_ux, kl3_uy, kl3_uz, kl3_vx, kl3_vy, kl3_vz);\n"
        + "        kl3_x = kl3_vx + kl3_R * kl3_ux; kl3_y = kl3_vy + kl3_R * kl3_uy; kl3_z = kl3_vz + kl3_R * kl3_uz;\n"
        + "      }\n"
        + "      if (kl3_Rm > 0.f && kl3_x * kl3_x + kl3_y * kl3_y + kl3_z * kl3_z >= kl3_Rm * kl3_Rm) continue;\n"
        + "      kl3_ox = kl3_x; kl3_oy = kl3_y; kl3_oz = kl3_z;\n"
        + "      kl3_slot = (kl3_k >= kl3_base) ? ((kl3_k == kl3_base) ? 1.f : 0.f) : (float) kl3_k / (float) max(kl3_base - 1, 1);\n"
        + "      break;\n"
        + "    }\n"
        + "  }\n"
        + "  if (kl3_slot < 0.f) {\n"
        + "    int kl3_k = kleinian3D_pick(RANDFLOAT(), " + P + ", 0);\n"
        + "    if (kl3_k >= 0) {\n"
        + "      if (kl3_hs) { float kl3_c1 = RANDFLOAT(); float kl3_c2 = RANDFLOAT(); kleinian3D_cell(kl3_c1, kl3_c2, kl3_lat, kl3_per, kl3_tbx, kl3_tby, kl3_tiles, &kl3_hsOx, &kl3_hsOy); }\n"
        + "      float kl3_r = kleinian3D_mirror(kl3_k, " + M + ");\n"
        + "      float kl3_uz = 2.f * RANDFLOAT() - 1.f;\n"
        + "      float kl3_ph = 6.28318530718f * RANDFLOAT();\n"
        + "      float kl3_rr = sqrtf(fmaxf(0.f, 1.f - kl3_uz * kl3_uz));\n"
        + "      float kl3_ux = kl3_rr * cosf(kl3_ph), kl3_uy = kl3_rr * sinf(kl3_ph);\n"
        + "      float kl3_R = kleinian3D_boundary(kl3_hs, kl3_mt, kl3_r, kl3_e, kl3_align, kl3_ux, kl3_uy, kl3_uz, kl3_vx, kl3_vy, kl3_vz);\n"
        + "      float kl3_t = (kl3_fmode == 1) ? 1.f : cbrtf(RANDFLOAT());\n"
        + "      float kl3_ext = ((kl3_fmode <= 1) ? __kleinian3D_fill_size : 1.f) * kl3_t * kl3_R;\n"
        + "      kl3_ox = kl3_vx + kl3_ext * kl3_ux;\n"
        + "      kl3_oy = kl3_vy + kl3_ext * kl3_uy;\n"
        + "      kl3_oz = kl3_vz + kl3_ext * kl3_uz;\n"
        + "      if (kl3_hs) kl3_oz = fabsf(kl3_oz);\n"
        + "      kl3_slot = (kl3_k >= kl3_base) ? ((kl3_k == kl3_base) ? 1.f : 0.f) : (float) kl3_k / (float) max(kl3_base - 1, 1);\n"
        + "    } else kl3_slot = 1.f;\n"
        + "  }\n"
        + "  if (kl3_hs) kleinian3D_wrap(&kl3_ox, &kl3_oy, kl3_lat, kl3_per, kl3_tbx, kl3_tby, kl3_tiles);\n"
        + "  __px += __kleinian3D * kl3_sc * kl3_ox;\n"
        + "  __py += __kleinian3D * kl3_sc * kl3_oy;\n"
        + "  __pz += __kleinian3D * kl3_sc * kl3_oz;\n"
        + "  __doHide = ((int) __kleinian3D_show_seeds == 0) || kleinian3D_cut(kl3_cut, __kleinian3D_cut_offset, __kleinian3D * kl3_sc * kl3_ox, __kleinian3D * kl3_sc * kl3_oy, __kleinian3D * kl3_sc * kl3_oz);\n"
        + "  if (kl3_cmode == 2) __pal = 0.f;\n"
        + "  else if (kl3_cmode == 1) __pal = kl3_slot;\n"
        + "} else {\n"
        + "  int kl3_setHide = (__kleinian3D_fill > 0.f || kl3_cut != 0);\n"
        + "  float kl3_qx = __x / kl3_sc, kl3_qy = __y / kl3_sc, kl3_qz = __z / kl3_sc;\n"
        + "  int kl3_k = kleinian3D_pick(RANDFLOAT(), " + P + ", 1);\n"
        + "  int kl3_ident = (kl3_k < 0);\n"
        + "  int kl3_kind = 0;\n"
        + "  if (!kl3_ident) {\n"
        + "    int kl3_isMir = kl3_k < kl3_base + 2;\n"
        + "    float kl3_r = 0.f, kl3_R = 0.f, kl3_dx = 0.f, kl3_dy = 0.f, kl3_dz = 0.f, kl3_d2 = 0.f, kl3_d = 0.f;\n"
        + "    if (kl3_isMir) {\n"
        + "      if (kl3_hs) kleinian3D_neighbour(RANDFLOAT(), kl3_qx, kl3_qy, kl3_k, kl3_lat, kl3_per, kl3_tbx, kl3_tby, kl3_dualX, kl3_dualY, &kl3_hsOx, &kl3_hsOy);\n"
        + "      kl3_r = kleinian3D_mirror(kl3_k, " + M + ");\n"
        + "      kl3_dx = kl3_qx - kl3_vx; kl3_dy = kl3_qy - kl3_vy; kl3_dz = kl3_qz - kl3_vz;\n"
        + "      kl3_d2 = kl3_dx * kl3_dx + kl3_dy * kl3_dy + kl3_dz * kl3_dz;\n"
        + "      kl3_d = sqrtf(kl3_d2);\n"
        + "      kl3_R = (kl3_d > 1.0e-12f) ? kleinian3D_boundary(kl3_hs, kl3_mt, kl3_r, kl3_e, kl3_align, kl3_dx / kl3_d, kl3_dy / kl3_d, kl3_dz / kl3_d, kl3_vx, kl3_vy, kl3_vz) : kl3_r;\n"
        + "    }\n"
        + "    if ((int) __kleinian3D_mode == 1) {\n"
        + "      int kl3_tries = 0;\n"
        + "      while (kl3_isMir && (kl3_d <= kl3_R) && kl3_tries < 4) {\n"
        + "        kl3_k = kleinian3D_pick(RANDFLOAT(), " + P + ", 1);\n"
        + "        kl3_isMir = kl3_k < kl3_base + 2;\n"
        + "        if (kl3_isMir) {\n"
        + "          if (kl3_hs) kleinian3D_neighbour(RANDFLOAT(), kl3_qx, kl3_qy, kl3_k, kl3_lat, kl3_per, kl3_tbx, kl3_tby, kl3_dualX, kl3_dualY, &kl3_hsOx, &kl3_hsOy);\n"
        + "          kl3_r = kleinian3D_mirror(kl3_k, " + M + ");\n"
        + "          kl3_dx = kl3_qx - kl3_vx; kl3_dy = kl3_qy - kl3_vy; kl3_dz = kl3_qz - kl3_vz;\n"
        + "          kl3_d2 = kl3_dx * kl3_dx + kl3_dy * kl3_dy + kl3_dz * kl3_dz;\n"
        + "          kl3_d = sqrtf(kl3_d2);\n"
        + "          kl3_R = (kl3_d > 1.0e-12f) ? kleinian3D_boundary(kl3_hs, kl3_mt, kl3_r, kl3_e, kl3_align, kl3_dx / kl3_d, kl3_dy / kl3_d, kl3_dz / kl3_d, kl3_vx, kl3_vy, kl3_vz) : kl3_r;\n"
        + "        }\n"
        + "        kl3_tries++;\n"
        + "      }\n"
        + "      if (kl3_isMir && kl3_d <= kl3_R) kl3_ident = 1;\n"
        + "    }\n"
        + "    if (!kl3_ident) {\n"
        + "      if (kl3_isMir) {\n"
        + "        if (!(kl3_d > 1.0e-12f)) kl3_ident = 1;\n"
        + "        else {\n"
        + "          float kl3_f = kl3_R * kl3_R / kl3_d2;\n"
        + "          kl3_rx = kl3_vx + kl3_f * kl3_dx; kl3_ry = kl3_vy + kl3_f * kl3_dy; kl3_rz = kl3_vz + kl3_f * kl3_dz;\n"
        + "          kl3_kind = 0;\n"
        + "        }\n"
        + "      } else if (kl3_k == kl3_base + 2 || kl3_k == kl3_base + 3) {\n"
        + "        if (!kleinian3D_screw(kl3_qx, kl3_qy, kl3_qz, kl3_k == kl3_base + 2, kl3_hs, kl3_sK, kl3_sCos, kl3_sSin, kl3_sax, kl3_say, kl3_saz, kl3_sR0, &kl3_rx, &kl3_ry, &kl3_rz)) kl3_ident = 1;\n"
        + "        kl3_kind = 1;\n"
        + "      } else {\n"
        + "        int kl3_dir = kl3_k - kl3_base - 4;\n"
        + "        float kl3_tx = (kl3_dir < 2) ? kl3_per : kl3_tbx;\n"
        + "        float kl3_ty = (kl3_dir < 2) ? 0.f : kl3_tby;\n"
        + "        float kl3_sg = ((kl3_dir & 1) == 0) ? 1.f : -1.f;\n"
        + "        kl3_rx = kl3_qx + kl3_sg * kl3_tx; kl3_ry = kl3_qy + kl3_sg * kl3_ty; kl3_rz = kl3_qz;\n"
        + "        kl3_kind = 2;\n"
        + "      }\n"
        + "    }\n"
        + "  }\n"
        + "  if (kl3_ident) {\n"
        + "    __px += __kleinian3D * __x; __py += __kleinian3D * __y; __pz += __kleinian3D * __z;\n"
        + "    if (kl3_setHide) __doHide = kleinian3D_cut(kl3_cut, __kleinian3D_cut_offset, __kleinian3D * __x, __kleinian3D * __y, __kleinian3D * __z);\n"
        + "  } else {\n"
        + "    if (kl3_hs) kleinian3D_wrap(&kl3_rx, &kl3_ry, kl3_lat, kl3_per, kl3_tbx, kl3_tby, kl3_tiles);\n"
        + "    float kl3_fx = __kleinian3D * kl3_sc * kl3_rx, kl3_fy = __kleinian3D * kl3_sc * kl3_ry, kl3_fz = __kleinian3D * kl3_sc * kl3_rz;\n"
        + "    __px += kl3_fx; __py += kl3_fy; __pz += kl3_fz;\n"
        + "    if (kl3_setHide) __doHide = kleinian3D_cut(kl3_cut, __kleinian3D_cut_offset, kl3_fx, kl3_fy, kl3_fz);\n"
        + "    if (kl3_cmode == 1) {\n"
        + "      if (kl3_kind == 2) __pal = kl3_c0;\n"
        + "      else {\n"
        + "        float kl3_slot = (kl3_kind == 1) ? 0.5f : ((kl3_k >= kl3_base) ? ((kl3_k == kl3_base) ? 1.f : 0.f) : (float) kl3_k / (float) max(kl3_base - 1, 1));\n"
        + "        __pal = kl3_c0 * (1.f - kl3_cs) + kl3_cs * kl3_slot;\n"
        + "      }\n"
        + "    } else if (kl3_cmode == 2) {\n"
        + "      __pal = (kl3_kind == 2) ? kl3_c0 : kl3_c0 + (1.f - kl3_c0) * kl3_cs;\n"
        + "    }\n"
        + "    if (kl3_cmode != 0) __pal = fminf(1.f, fmaxf(0.f, __pal));\n"
        + "  }\n"
        + "}\n";
  }

  // ---------------------------------------------------------------------------------------------
  // parameters
  // ---------------------------------------------------------------------------------------------

  @Override
  public String getName() {
    return "kleinian3D";
  }

  /** whether a parameter applies to the current settings (only those are shown in the editor) */
  private boolean isVisible(String p) {
    boolean ball = (space == 0);
    if (p.equals(PARAM_ARRANGEMENT) || p.equals(PARAM_ALTERNATE) || p.equals(PARAM_ROTATION) || p.equals(PARAM_TILT)
        || p.equals(PARAM_STRETCH) || p.equals(PARAM_OUTER)) return ball;
    if (p.equals(PARAM_N)) return ball && (arrangement == 7 || arrangement == 8);
    if (p.equals(PARAM_HEIGHT)) return ball && arrangement == 8;
    if (p.equals(PARAM_POLES)) return ball && arrangement == 7;
    if (p.equals(PARAM_MIRRORS)) return ball && arrangement <= 4;
    if (p.equals(PARAM_INNER_RADIUS)) return inner > 0.0;
    if (p.equals(PARAM_OUTER_RADIUS)) return ball && outer > 0.0;
    if (p.equals(PARAM_ALIGN)) return ball && Math.abs(squareness - 1.0) >= 1.0e-9;
    if (p.equals(PARAM_SCREW_SCALE) || p.equals(PARAM_SCREW_ANGLE)) return screw > 0.0;
    if (p.equals(PARAM_SCREW_TILT) || p.equals(PARAM_SCREW_TURN)) return ball && screw > 0.0;
    if (p.equals(PARAM_LATTICE) || p.equals(PARAM_PERIOD) || p.equals(PARAM_TRANSLATE) || p.equals(PARAM_TILES)) return !ball;
    if (p.equals(PARAM_FILL_MODE) || p.equals(PARAM_SHOW_SEEDS)) return fill > 0.0;
    if (p.equals(PARAM_FILL_SIZE)) return fill > 0.0 && fill_mode <= 1;
    if (p.equals(PARAM_CUT_OFFSET)) return cutaway != 0;
    if (p.equals(PARAM_COLOR_SPEED)) return color_mode != 0;
    return true; // space, scale, radius, inner, squareness, screw, mode, fill, cutaway, color_mode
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
    return PARAM_SPACE.equalsIgnoreCase(pName) || PARAM_ARRANGEMENT.equalsIgnoreCase(pName) || PARAM_INNER.equalsIgnoreCase(pName)
        || PARAM_OUTER.equalsIgnoreCase(pName) || PARAM_SQUARENESS.equalsIgnoreCase(pName) || PARAM_SCREW.equalsIgnoreCase(pName)
        || PARAM_FILL.equalsIgnoreCase(pName) || PARAM_FILL_MODE.equalsIgnoreCase(pName) || PARAM_CUTAWAY.equalsIgnoreCase(pName)
        || PARAM_COLOR_MODE.equalsIgnoreCase(pName);
  }

  private Object[] allParameterValues() {
    return new Object[]{
        space, arrangement, n, height, poles,
        scale, radius, alternate, rotation, tilt, stretch,
        mirrors, inner, inner_radius, outer, outer_radius,
        squareness, align,
        screw, screw_scale, screw_angle, screw_tilt, screw_turn,
        lattice, period, translate, tiles,
        mode,
        fill, fill_mode, fill_size, show_seeds,
        cutaway, cut_offset,
        color_mode, color_speed
    };
  }

  @Override
  public void setParameter(String pName, double pValue) {
    if (PARAM_SPACE.equalsIgnoreCase(pName)) {
      space = limitIntVal((int) pValue, 0, 1);
    } else if (PARAM_ARRANGEMENT.equalsIgnoreCase(pName)) {
      arrangement = limitIntVal((int) pValue, 0, ARRANGEMENT_COUNT - 1);
    } else if (PARAM_N.equalsIgnoreCase(pName)) {
      n = limitIntVal((int) pValue, 3, 48);
    } else if (PARAM_HEIGHT.equalsIgnoreCase(pName)) {
      height = pValue;
    } else if (PARAM_POLES.equalsIgnoreCase(pName)) {
      poles = pValue;
    } else if (PARAM_SCALE.equalsIgnoreCase(pName)) {
      scale = pValue;
    } else if (PARAM_RADIUS.equalsIgnoreCase(pName)) {
      radius = pValue;
    } else if (PARAM_ALTERNATE.equalsIgnoreCase(pName)) {
      alternate = pValue;
    } else if (PARAM_ROTATION.equalsIgnoreCase(pName)) {
      rotation = pValue;
    } else if (PARAM_TILT.equalsIgnoreCase(pName)) {
      tilt = pValue;
    } else if (PARAM_STRETCH.equalsIgnoreCase(pName)) {
      stretch = pValue;
    } else if (PARAM_MIRRORS.equalsIgnoreCase(pName)) {
      mirrors = limitIntVal((int) pValue, 0, 2);
    } else if (PARAM_INNER.equalsIgnoreCase(pName)) {
      inner = pValue;
    } else if (PARAM_INNER_RADIUS.equalsIgnoreCase(pName)) {
      inner_radius = pValue;
    } else if (PARAM_OUTER.equalsIgnoreCase(pName)) {
      outer = pValue;
    } else if (PARAM_OUTER_RADIUS.equalsIgnoreCase(pName)) {
      outer_radius = pValue;
    } else if (PARAM_SQUARENESS.equalsIgnoreCase(pName)) {
      squareness = pValue;
    } else if (PARAM_ALIGN.equalsIgnoreCase(pName)) {
      align = limitIntVal((int) pValue, 0, 1);
    } else if (PARAM_SCREW.equalsIgnoreCase(pName)) {
      screw = pValue;
    } else if (PARAM_SCREW_SCALE.equalsIgnoreCase(pName)) {
      screw_scale = pValue;
    } else if (PARAM_SCREW_ANGLE.equalsIgnoreCase(pName)) {
      screw_angle = pValue;
    } else if (PARAM_SCREW_TILT.equalsIgnoreCase(pName)) {
      screw_tilt = pValue;
    } else if (PARAM_SCREW_TURN.equalsIgnoreCase(pName)) {
      screw_turn = pValue;
    } else if (PARAM_LATTICE.equalsIgnoreCase(pName)) {
      lattice = limitIntVal((int) pValue, 0, 2);
    } else if (PARAM_PERIOD.equalsIgnoreCase(pName)) {
      period = pValue;
    } else if (PARAM_TRANSLATE.equalsIgnoreCase(pName)) {
      translate = pValue;
    } else if (PARAM_TILES.equalsIgnoreCase(pName)) {
      tiles = limitIntVal((int) pValue, 1, 64);
    } else if (PARAM_MODE.equalsIgnoreCase(pName)) {
      mode = limitIntVal((int) pValue, 0, 1);
    } else if (PARAM_FILL.equalsIgnoreCase(pName)) {
      fill = limitVal(pValue, 0.0, 1.0);
    } else if (PARAM_FILL_MODE.equalsIgnoreCase(pName)) {
      fill_mode = limitIntVal((int) pValue, 0, 4);
    } else if (PARAM_FILL_SIZE.equalsIgnoreCase(pName)) {
      fill_size = limitVal(pValue, 0.0, 1.0);
    } else if (PARAM_SHOW_SEEDS.equalsIgnoreCase(pName)) {
      show_seeds = limitIntVal((int) pValue, 0, 1);
    } else if (PARAM_CUTAWAY.equalsIgnoreCase(pName)) {
      cutaway = limitIntVal((int) pValue, 0, 3);
    } else if (PARAM_CUT_OFFSET.equalsIgnoreCase(pName)) {
      cut_offset = pValue;
    } else if (PARAM_COLOR_MODE.equalsIgnoreCase(pName)) {
      color_mode = limitIntVal((int) pValue, 0, 2);
    } else if (PARAM_COLOR_SPEED.equalsIgnoreCase(pName)) {
      color_speed = limitVal(pValue, 0.0, 1.0);
    } else {
      throw new IllegalArgumentException(pName);
    }
  }

  @Override
  public void randomize() {
    space = (Math.random() < 0.75) ? 0 : 1;
    arrangement = (int) (Math.random() * ARRANGEMENT_COUNT);
    n = 4 + (int) (Math.random() * 10);
    height = (Math.random() < 0.6) ? 1.0 : 0.6 + Math.random() * 0.9;
    poles = (Math.random() < 0.5) ? 0.0 : 0.6 + Math.random() * 0.8;
    scale = 1.0;
    radius = (Math.random() < 0.5) ? 1.0 : 0.85 + Math.random() * 0.2;
    alternate = (Math.random() < 0.7) ? 1.0 : 0.6 + Math.random() * 0.5;
    rotation = (Math.random() < 0.6) ? 0.0 : Math.random() * 2.0 - 1.0;
    tilt = (Math.random() < 0.6) ? 0.0 : Math.random() - 0.5;
    stretch = (Math.random() < 0.7) ? 1.0 : 0.6 + Math.random() * 0.9;
    mirrors = (int) (Math.random() * 3);
    inner = (Math.random() < 0.5) ? 0.0 : 0.3 + Math.random();
    inner_radius = 1.0;
    outer = (Math.random() < 0.8) ? 0.0 : 0.2 + Math.random() * 0.6;
    outer_radius = 1.0;
    squareness = (Math.random() < 0.5) ? 1.0 : 0.4 + Math.random() * 1.8;
    align = (Math.random() < 0.5) ? 0 : 1;
    screw = (Math.random() < 0.6) ? 0.0 : 0.2 + Math.random() * 1.5;
    screw_scale = 1.1 + Math.random() * 1.5;
    screw_angle = Math.random() - 0.5;
    screw_tilt = (Math.random() < 0.6) ? 0.0 : Math.random() - 0.5;
    screw_turn = Math.random() * 2.0 - 1.0;
    lattice = (int) (Math.random() * 3);
    period = 1.0;
    translate = (Math.random() < 0.7) ? 0.0 : 0.2 + Math.random();
    tiles = 3 + (int) (Math.random() * 6);
    mode = (Math.random() < 0.5) ? 0 : 1;
    fill = (Math.random() < 0.5) ? 0.0 : 0.02 + Math.random() * 0.1;
    fill_mode = (int) (Math.random() * 5);
    fill_size = 0.4 + Math.random() * 0.6;
    show_seeds = 0;
    cutaway = 0;
    cut_offset = 0.0;
    color_mode = 1 + (int) (Math.random() * 2);
    color_speed = 0.2 + Math.random() * 0.6;
  }

  @Override
  public void mutate(double pAmount) {
    switch ((int) (Math.random() * 35)) {
      case 0: arrangement = (arrangement + 1) % ARRANGEMENT_COUNT; break;
      case 1: n = limitIntVal(n + ((Math.random() < 0.5) ? -1 : 1), 3, 48); break;
      case 2: height += mutateStep(height, pAmount); break;
      case 3: poles += mutateStep(poles, pAmount); break;
      case 4: scale += mutateStep(scale, pAmount); break;
      case 5: radius += mutateStep(radius, pAmount); break;
      case 6: alternate += mutateStep(alternate, pAmount); break;
      case 7: rotation += mutateStep(rotation, pAmount); break;
      case 8: tilt += mutateStep(tilt, pAmount); break;
      case 9: stretch += mutateStep(stretch, pAmount); break;
      case 10: mirrors = (mirrors + 1) % 3; break;
      case 11: inner += mutateStep(inner, pAmount); break;
      case 12: inner_radius += mutateStep(inner_radius, pAmount); break;
      case 13: outer += mutateStep(outer, pAmount); break;
      case 14: outer_radius += mutateStep(outer_radius, pAmount); break;
      case 15: squareness += mutateStep(squareness, pAmount); break;
      case 16: align = 1 - align; break;
      case 17: mode = 1 - mode; break;
      case 18: fill = limitVal(fill + mutateStep(fill, pAmount), 0.0, 1.0); break;
      case 19: fill_mode = (fill_mode + 1) % 5; break;
      case 20: fill_size = limitVal(fill_size + mutateStep(fill_size, pAmount), 0.0, 1.0); break;
      case 21: show_seeds = 1 - show_seeds; break;
      case 22: color_mode = (color_mode + 1) % 3; break;
      case 23: cut_offset += mutateStep(cut_offset, pAmount); break;
      case 24: screw += mutateStep(screw, pAmount); break;
      case 25: screw_scale += mutateStep(screw_scale, pAmount); break;
      case 26: screw_angle += mutateStep(screw_angle, pAmount); break;
      case 27: screw_tilt += mutateStep(screw_tilt, pAmount); break;
      case 28: screw_turn += mutateStep(screw_turn, pAmount); break;
      case 29: space = 1 - space; break;
      case 30: lattice = (lattice + 1) % 3; break;
      case 31: period += mutateStep(period, pAmount); break;
      case 32: translate += mutateStep(translate, pAmount); break;
      case 33: tiles = limitIntVal(tiles + ((Math.random() < 0.5) ? -1 : 1), 1, 64); break;
      default: color_speed = limitVal(color_speed + mutateStep(color_speed, pAmount), 0.0, 1.0); break;
    }
  }

  @Override
  public VariationFuncType[] getVariationTypes() {
    return new VariationFuncType[]{VariationFuncType.VARTYPE_3D, VariationFuncType.VARTYPE_SUPPORTS_GPU};
  }
}
