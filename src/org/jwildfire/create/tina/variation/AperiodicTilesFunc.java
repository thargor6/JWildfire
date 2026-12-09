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
package org.jwildfire.create.tina.variation;

import org.jwildfire.base.Tools;
import org.jwildfire.create.tina.base.Layer;
import org.jwildfire.create.tina.base.XForm;
import org.jwildfire.create.tina.base.XYZPoint;

/**
 * aperiodic_tiles v1.0 - exact aperiodic and quasiperiodic tilings as a flame variation.
 *
 * tiling (every tile is stored exactly, as an affine map from its prototile):
 *   0 hat            the 2023 aperiodic monotile (Smith, Myers, Kaplan, Goodman-Strauss) by H/T/P/F metatile
 *                    substitution; 1 hat in about 7.85 is reflected (exactly 1 / (1 + phi^4) in the limit)
 *   1 spectre        the chiral aperiodic monotile (same authors), 9-label supertile substitution with the
 *                    two-spectre "mystic"; no reflected tiles
 *   2 penrose_rhomb  Penrose P3, thick and thin rhombs, from Robinson-triangle deflation
 *   3 penrose_kite   Penrose P2, kites and darts
 *   4 multigrid      de Bruijn n-grid rhomb tilings, n = order: 4 Ammann-Beenker, 5 Penrose rhombs
 *                    (grid_sum 0) or generalised Penrose (grid_sum not 0), 6, 7, 8 ... 2n-fold quasicrystals
 * depth      substitution levels (hat <= 6, spectre <= 5, Penrose: depth + 3 deflations <= 10; multigrid: radius)
 * root       hat: 0 H, 1 T, 2 P, 3 F metatile; spectre: 0 Gamma, 1 Delta, 2 Theta, 3 Lambda, 4 Xi, 5 Pi,
 *            6 Sigma, 7 Phi, 8 Psi supertile
 * patch      0 disk: the largest disk the patch covers completely (plus every tile reaching into it) becomes
 *            the unit disk; 1 supertile: the whole supertile, scaled to the unit disk
 * order, seed, grid_sum   multigrid only
 *
 * mode
 *   0 fold   kaleidoscope: the point is located in its tile, mapped back to the prototile and copied into a
 *            random tile of the same shape
 *   1 fill   the tiling itself: a uniform random point in a random tile (area weighted); input ignored
 *   2 map    the input point is taken in prototile coordinates (unit disk around the tile centre) and copied
 *            into a random tile, so a small IFS appears in every tile in that tile's orientation
 * size, rotate, clip   radius of the patch in the flame, rotation (degrees), circular cut (0 off, else radius 0..1)
 * gap        shrinks every tile towards its centre
 * edges      pulls points onto the tile outline (1 = outlines only)
 * curve      S-shaped outlines (edge-to-edge tilings only: spectre, Penrose, multigrid); used by edges
 * tile_clip  map mode, points outside the prototile: 0 keep, 1 hide (for final transforms), 2 onto the outline
 *
 * direct_color: 0 off, 1 tile class (hat H/T/P/F, spectre label with Gamma1/Gamma2, rhomb type),
 *   2 reflected (hat) / mystic (spectre) / handedness, 3 orientation, 4 random per tile,
 *   5 supertile dc_level levels up (multigrid: 2^dc_level grid blocks), 6 distance of the tile from the centre,
 *   7 radial inside the tile, 8 distance to the outline, 9 input colour shifted per tile,
 *   10 substitution order, 11 class with reflected tiles in their own colours
 *   dc_scale, dc_offset, dc_wrap (0 auto, 1 clamp, 2 wrap, 3 mirror), dc_blend
 *
 * Every patch is built once and shared through a cache between instances and render threads.
 *
 * Written in the Java 1.4 dialect accepted by the Janino build bundled with JWildfire, so it can be
 * pasted unchanged into custom_wf_full: no for-each, no autoboxing, no generics, no static imports.
 */
public class AperiodicTilesFunc extends VariationFunc {
  private static final long serialVersionUID = 1L;

  private static final String PARAM_TILING = "tiling";
  private static final String PARAM_DEPTH = "depth";
  private static final String PARAM_ROOT = "root";
  private static final String PARAM_PATCH = "patch";
  private static final String PARAM_ORDER = "order";
  private static final String PARAM_SEED = "seed";
  private static final String PARAM_GRID_SUM = "grid_sum";
  private static final String PARAM_MODE = "mode";
  private static final String PARAM_SIZE = "size";
  private static final String PARAM_ROTATE = "rotate";
  private static final String PARAM_CLIP = "clip";
  private static final String PARAM_GAP = "gap";
  private static final String PARAM_EDGES = "edges";
  private static final String PARAM_CURVE = "curve";
  private static final String PARAM_TILE_CLIP = "tile_clip";
  private static final String PARAM_DIRECT_COLOR = "direct_color";
  private static final String PARAM_DC_LEVEL = "dc_level";
  private static final String PARAM_DC_SCALE = "dc_scale";
  private static final String PARAM_DC_OFFSET = "dc_offset";
  private static final String PARAM_DC_WRAP = "dc_wrap";
  private static final String PARAM_DC_BLEND = "dc_blend";

  private static final String[] paramNames = {PARAM_TILING, PARAM_DEPTH, PARAM_ROOT, PARAM_PATCH, PARAM_ORDER, PARAM_SEED, PARAM_GRID_SUM,
      PARAM_MODE, PARAM_SIZE, PARAM_ROTATE, PARAM_CLIP, PARAM_GAP, PARAM_EDGES, PARAM_CURVE, PARAM_TILE_CLIP, PARAM_DIRECT_COLOR, PARAM_DC_LEVEL,
      PARAM_DC_SCALE, PARAM_DC_OFFSET, PARAM_DC_WRAP, PARAM_DC_BLEND};

  public static final int TILING_HAT = 0;
  public static final int TILING_SPECTRE = 1;
  public static final int TILING_PENROSE_RHOMB = 2;
  public static final int TILING_PENROSE_KITE = 3;
  public static final int TILING_MULTIGRID = 4;

  public static final int MODE_FOLD = 0;
  public static final int MODE_FILL = 1;
  public static final int MODE_MAP = 2;

  public static final int DC_OFF = 0;
  public static final int DC_CLASS = 1;
  public static final int DC_REFLECT = 2;
  public static final int DC_ORIENT = 3;
  public static final int DC_RANDOM = 4;
  public static final int DC_SUPER = 5;
  public static final int DC_CENTRE = 6;
  public static final int DC_RADIAL = 7;
  public static final int DC_EDGE = 8;
  public static final int DC_SHIFT = 9;
  public static final int DC_ORDER = 10;
  public static final int DC_CLASS_REFLECT = 11;
  public static final int DC_MAX = 11;

  private static final int MAX_TILES = 150000;
  private static final double HR3 = Math.sqrt(3.0) / 2.0;
  private static final double PHI = (1.0 + Math.sqrt(5.0)) / 2.0;

  private int tiling = TILING_HAT;
  private int depth = 4;
  private int root = 0;
  private int patch = 0;
  private int order = 5;
  private int seed = 1;
  private double grid_sum = 0.0;
  private int mode = MODE_FILL;
  private double size = 2.0;
  private double rotate = 0.0;
  private double clip = 0.0;
  private double gap = 0.0;
  private double edges = 0.0;
  private double curve = 0.0;
  private int tile_clip = 0;
  private int direct_color = DC_CLASS;
  private int dc_level = 1;
  private double dc_scale = 1.0;
  private double dc_offset = 0.0;
  private int dc_wrap = 0;
  private double dc_blend = 1.0;

  // ---------------------------------------------------------------------------------------------
  // patch data (immutable once built, shared through the cache)

  static final class Patch {
    int n;                    // tiles
    int nProto;
    double[][] protoPoly;     // per prototile: flat x0 y0 x1 y1 ... (centroid at 0, max radius 1)
    double[][] protoTri;      // per prototile: triangles x0 y0 x1 y1 x2 y2 ...
    double[][] protoTriCum;   // cumulative triangle areas (last = area)
    double[] protoArea;
    int[] proto;              // per tile
    double[] m;               // per tile 6: prototile (normalized) -> patch (normalized, radius 1)
    double[] mi;              // inverse
    double[] cx, cy;          // tile centroid in the patch
    double[] scale;           // tile scale (sqrt |det|)
    int[] cls;                // class label
    int nClasses;
    boolean[] refl;
    double[] ang;             // orientation 0..1
    double[] rnd;             // random per tile 0..1
    long[][] sup;             // prefix hashes of the substitution path, root first
    int[] sx, sy;             // multigrid: grid position for supertile colouring
    double normX, normY, normR; // patch = (raw - norm) / normR
    double gx0, gy0, gcell;   // lookup grid
    int gnx, gny;
    int[] gstart, gidx;
    boolean edgeToEdge;
  }

  private static final java.util.HashMap CACHE = new java.util.HashMap();

  // ---------------------------------------------------------------------------------------------

  private transient Patch _p;
  private transient int[] _active;          // active tile indices (after clip)
  private transient boolean[] _isActive;
  private transient int[][] _activeByProto;  // active tiles per prototile
  private transient double[] _fillCum;      // cumulative area over active tiles (fill mode)
  private transient double _cosR, _sinR;
  private transient double _curveAmp;

  @Override
  public void init(FlameTransformationContext pContext, Layer pLayer, XForm pXForm, double pAmount) {
    String key = tiling + "/" + depth + "/" + root + "/" + patch + "/" + order + "/" + seed + "/" + grid_sum;
    synchronized (CACHE) {
      Object o = CACHE.get(key);
      if (o == null) {
        o = build(tiling, depth, root, patch, order, seed, grid_sum);
        if (CACHE.size() > 16)
          CACHE.clear();
        CACHE.put(key, o);
      }
      _p = (Patch) o;
    }
    Patch p = _p;
    // active tiles (circular clip of the patch)
    int cnt = 0;
    _isActive = new boolean[p.n];
    double cr = (clip > 0.0) ? clip : 10.0;
    for (int i = 0; i < p.n; i++) {
      if (p.cx[i] * p.cx[i] + p.cy[i] * p.cy[i] <= cr * cr) {
        _isActive[i] = true;
        cnt++;
      }
    }
    if (cnt == 0) {
      // clip smaller than every tile: keep the tile nearest the centre
      int best = 0;
      double bd = 1e300;
      for (int i = 0; i < p.n; i++) {
        double d = p.cx[i] * p.cx[i] + p.cy[i] * p.cy[i];
        if (d < bd) {
          bd = d;
          best = i;
        }
      }
      _isActive[best] = true;
      cnt = 1;
    }
    _active = new int[cnt];
    int[] perProto = new int[p.nProto];
    int k = 0;
    for (int i = 0; i < p.n; i++)
      if (_isActive[i]) {
        _active[k++] = i;
        perProto[p.proto[i]]++;
      }
    _activeByProto = new int[p.nProto][];
    for (int q = 0; q < p.nProto; q++)
      _activeByProto[q] = new int[perProto[q]];
    int[] fillPos = new int[p.nProto];
    _fillCum = new double[cnt];
    double acc = 0.0;
    for (int j = 0; j < cnt; j++) {
      int i = _active[j];
      int q = p.proto[i];
      _activeByProto[q][fillPos[q]++] = i;
      acc += p.protoArea[q] * p.scale[i] * p.scale[i];
      _fillCum[j] = acc;
    }
    double r = rotate * Math.PI / 180.0;
    _cosR = Math.cos(r);
    _sinR = Math.sin(r);
    _curveAmp = p.edgeToEdge ? curve * 0.25 : 0.0;
  }

  @Override
  public void transform(FlameTransformationContext pContext, XForm pXForm, XYZPoint pAffineTP, XYZPoint pVarTP, double pAmount) {
    Patch p = _p;
    if (p == null || _active.length == 0)
      return;
    double lx, ly;
    int src = -1;
    int dst;
    if (mode == MODE_FILL) {
      // area-weighted random tile, uniform random point inside its prototile
      double u = pContext.random() * _fillCum[_fillCum.length - 1];
      int lo = 0, hi = _fillCum.length - 1;
      while (lo < hi) {
        int mid = (lo + hi) >> 1;
        if (_fillCum[mid] < u)
          lo = mid + 1;
        else
          hi = mid;
      }
      dst = _active[lo];
      double[] pt = randomInProto(p, p.proto[dst], pContext);
      lx = pt[0];
      ly = pt[1];
    } else {
      if (mode == MODE_FOLD) {
        // into the patch frame
        double x = pAffineTP.x / size, y = pAffineTP.y / size;
        double ux = _cosR * x + _sinR * y;
        double uy = -_sinR * x + _cosR * y;
        src = locate(p, ux, uy);
        if (src < 0) {
          // no active tile anywhere near (tight clip): measure from a random active tile
          int j = (int) (pContext.random() * _active.length);
          src = _active[(j >= _active.length) ? _active.length - 1 : j];
        }
        double[] mi = p.mi;
        int o = src * 6;
        lx = mi[o] * ux + mi[o + 1] * uy + mi[o + 2];
        ly = mi[o + 3] * ux + mi[o + 4] * uy + mi[o + 5];
      } else {
        lx = pAffineTP.x;
        ly = pAffineTP.y;
      }
      int q = (src >= 0) ? p.proto[src] : (int) (pContext.random() * p.nProto);
      if (q >= p.nProto)
        q = p.nProto - 1;
      int[] list = _activeByProto[q];
      if (list.length == 0)
        list = _active;
      int j = (int) (pContext.random() * list.length);
      if (j >= list.length)
        j = list.length - 1;
      dst = list[j];
    }

    // map mode: what to do with input points that fall outside the prototile
    if (tile_clip != 0 && mode == MODE_MAP && !insidePoly(p.protoPoly[p.proto[dst]], lx, ly)) {
      if (tile_clip == 1) {
        // hide (meant for final transforms)
        pVarTP.doHide = true;
        return;
      }
      // pull onto the tile outline
      double[] e = nearestEdge(p, p.proto[dst], lx, ly, false);
      lx = e[0];
      ly = e[1];
    }

    // gap: shrink towards the tile centre
    if (gap != 0.0) {
      lx *= (1.0 - gap);
      ly *= (1.0 - gap);
    }
    // edges: pull towards the nearest tile edge
    double eDist = 0.0;
    if (edges != 0.0 || direct_color == DC_EDGE) {
      double[] e = nearestEdge(p, p.proto[dst], lx, ly, (p.m[dst * 6] * p.m[dst * 6 + 4] - p.m[dst * 6 + 1] * p.m[dst * 6 + 3]) < 0.0);
      eDist = Math.sqrt((e[0] - lx) * (e[0] - lx) + (e[1] - ly) * (e[1] - ly));
      lx += edges * (e[0] - lx);
      ly += edges * (e[1] - ly);
    }

    // into the patch, then the world
    double[] m = p.m;
    int o = dst * 6;
    double px = m[o] * lx + m[o + 1] * ly + m[o + 2];
    double py = m[o + 3] * lx + m[o + 4] * ly + m[o + 5];
    double wx = (_cosR * px - _sinR * py) * size;
    double wy = (_sinR * px + _cosR * py) * size;
    pVarTP.x += pAmount * wx;
    pVarTP.y += pAmount * wy;
    if (pContext.isPreserveZCoordinate())
      pVarTP.z += pAmount * pAffineTP.z;

    if (direct_color != DC_OFF) {
      double c;
      boolean cyclic = false;
      switch (direct_color) {
        case DC_CLASS:
          c = (p.cls[dst] + 0.5) / p.nClasses;
          break;
        case DC_REFLECT:
          c = p.refl[dst] ? 1.0 : 0.0;
          break;
        case DC_ORIENT:
          c = p.ang[dst];
          cyclic = true;
          break;
        case DC_RANDOM:
          c = p.rnd[dst];
          cyclic = true;
          break;
        case DC_SUPER:
          c = superColour(p, dst);
          cyclic = true;
          break;
        case DC_CENTRE:
          c = Math.sqrt(p.cx[dst] * p.cx[dst] + p.cy[dst] * p.cy[dst]);
          break;
        case DC_RADIAL:
          c = Math.sqrt(lx * lx + ly * ly);
          break;
        case DC_EDGE:
          c = eDist * 2.0;
          break;
        case DC_SHIFT:
          c = pAffineTP.color + p.rnd[dst];
          cyclic = true;
          break;
        case DC_ORDER:
          c = (dst + 0.5) / p.n;
          break;
        case DC_CLASS_REFLECT:
          c = (p.cls[dst] + (p.refl[dst] ? p.nClasses : 0) + 0.5) / (2.0 * p.nClasses);
          break;
        default:
          c = pAffineTP.color;
          break;
      }
      c = c * dc_scale + dc_offset;
      int wrap = (dc_wrap == 0) ? (cyclic ? 2 : 1) : dc_wrap;
      if (wrap == 2) {
        c = c - Math.floor(c);
      } else if (wrap == 3) {
        double t = (c * 0.5 - Math.floor(c * 0.5)) * 2.0;
        c = (t > 1.0) ? 2.0 - t : t;
      } else {
        c = (c < 0.0) ? 0.0 : (c > 1.0 ? 1.0 : c);
      }
      if (dc_blend != 1.0)
        c = Math.max(0.0, Math.min(1.0, pAffineTP.color + dc_blend * (c - pAffineTP.color)));
      pVarTP.color = c;
    }
  }

  private double superColour(Patch p, int t) {
    if (p.sup != null && p.sup[t] != null) {
      long[] s = p.sup[t];
      int d = s.length - 1 - dc_level;
      if (d < 0)
        d = 0;
      return hash01(s[d]);
    }
    // multigrid: blocks of 2^level grid cells
    int sh = (dc_level < 0) ? 0 : (dc_level > 20 ? 20 : dc_level);
    long h = ((long) (p.sx[t] >> sh)) * 73856093L ^ ((long) (p.sy[t] >> sh)) * 19349663L;
    return hash01(h);
  }

  private static double hash01(long h) {
    h ^= (h >>> 33);
    h *= 0xff51afd7ed558ccdL;
    h ^= (h >>> 33);
    h *= 0xc4ceb9fe1a85ec53L;
    h ^= (h >>> 33);
    return ((h >>> 11) & 0xFFFFFFFFFFFFFL) / (double) 0x10000000000000L;
  }

  // ---------------------------------------------------------------------------------------------
  // geometry helpers on the normalized prototiles

  private static boolean insidePoly(double[] poly, double x, double y) {
    boolean in = false;
    int n = poly.length / 2;
    for (int i = 0, j = n - 1; i < n; j = i++) {
      double xi = poly[i * 2], yi = poly[i * 2 + 1], xj = poly[j * 2], yj = poly[j * 2 + 1];
      if ((yi > y) != (yj > y) && x < (xj - xi) * (y - yi) / (yj - yi) + xi)
        in = !in;
    }
    return in;
  }

  /** nearest point on the (optionally S-curved) prototile boundary */
  private double[] nearestEdge(Patch p, int q, double x, double y, boolean reflected) {
    double[] poly = p.protoPoly[q];
    int n = poly.length / 2;
    double bx = 0, by = 0, bd = 1e300;
    double amp = reflected ? -_curveAmp : _curveAmp;
    for (int i = 0; i < n; i++) {
      int j = (i + 1) % n;
      double ax = poly[i * 2], ay = poly[i * 2 + 1], cx = poly[j * 2], cy = poly[j * 2 + 1];
      double dx = cx - ax, dy = cy - ay;
      double l2 = dx * dx + dy * dy;
      double t = ((x - ax) * dx + (y - ay) * dy) / l2;
      t = (t < 0.0) ? 0.0 : (t > 1.0 ? 1.0 : t);
      double ex = ax + t * dx, ey = ay + t * dy;
      if (amp != 0.0) {
        // odd S-curve: the same curve seen from both tiles sharing the edge
        double s = amp * Math.sin(2.0 * Math.PI * t);
        ex += -dy * s;
        ey += dx * s;
      }
      double d = (ex - x) * (ex - x) + (ey - y) * (ey - y);
      if (d < bd) {
        bd = d;
        bx = ex;
        by = ey;
      }
    }
    return new double[]{bx, by};
  }

  private static double[] randomInProto(Patch p, int q, FlameTransformationContext ctx) {
    double[] cum = p.protoTriCum[q];
    double u = ctx.random() * cum[cum.length - 1];
    int t = 0;
    while (t < cum.length - 1 && cum[t] < u)
      t++;
    double[] tri = p.protoTri[q];
    double r1 = ctx.random(), r2 = ctx.random();
    if (r1 + r2 > 1.0) {
      r1 = 1.0 - r1;
      r2 = 1.0 - r2;
    }
    int o = t * 6;
    double x = tri[o] + r1 * (tri[o + 2] - tri[o]) + r2 * (tri[o + 4] - tri[o]);
    double y = tri[o + 1] + r1 * (tri[o + 3] - tri[o + 1]) + r2 * (tri[o + 5] - tri[o + 1]);
    return new double[]{x, y};
  }

  /** active tile containing (x, y) in patch coordinates; nearest active tile centre if none; -1 outside */
  private int locate(Patch p, double x, double y) {
    double fx = Math.floor((x - p.gx0) / p.gcell), fy = Math.floor((y - p.gy0) / p.gcell);
    // points off the grid are looked up in the nearest border cell (they then get the nearest tile)
    int gx = (int) ((fx < 0.0) ? 0.0 : ((fx > p.gnx - 1) ? p.gnx - 1 : fx));
    int gy = (int) ((fy < 0.0) ? 0.0 : ((fy > p.gny - 1) ? p.gny - 1 : fy));
    int best = -1;
    double bd = 1e300;
    for (int dy = -1; dy <= 1; dy++) {
      int cy = gy + dy;
      if (cy < 0 || cy >= p.gny)
        continue;
      for (int dx = -1; dx <= 1; dx++) {
        int cx = gx + dx;
        if (cx < 0 || cx >= p.gnx)
          continue;
        int cell = cy * p.gnx + cx;
        for (int k = p.gstart[cell]; k < p.gstart[cell + 1]; k++) {
          int t = p.gidx[k];
          if (!_isActive[t])
            continue;
          if (dx == 0 && dy == 0) {
            int o = t * 6;
            double lx = p.mi[o] * x + p.mi[o + 1] * y + p.mi[o + 2];
            double ly = p.mi[o + 3] * x + p.mi[o + 4] * y + p.mi[o + 5];
            if (lx * lx + ly * ly <= 1.0000001 && insidePoly(p.protoPoly[p.proto[t]], lx, ly))
              return t;
          }
          double d = (p.cx[t] - x) * (p.cx[t] - x) + (p.cy[t] - y) * (p.cy[t] - y);
          if (d < bd) {
            bd = d;
            best = t;
          }
        }
      }
    }
    // a tile's polygon may reach into the neighbouring cells: check the nearest candidate properly
    if (best >= 0) {
      int o = best * 6;
      double lx = p.mi[o] * x + p.mi[o + 1] * y + p.mi[o + 2];
      double ly = p.mi[o + 3] * x + p.mi[o + 4] * y + p.mi[o + 5];
      if (insidePoly(p.protoPoly[p.proto[best]], lx, ly))
        return best;
      // scan all candidates of the 3x3 block for containment
      for (int dy = -1; dy <= 1; dy++) {
        int cy = gy + dy;
        if (cy < 0 || cy >= p.gny)
          continue;
        for (int dx = -1; dx <= 1; dx++) {
          int cx = gx + dx;
          if (cx < 0 || cx >= p.gnx)
            continue;
          int cell = cy * p.gnx + cx;
          for (int k = p.gstart[cell]; k < p.gstart[cell + 1]; k++) {
            int t = p.gidx[k];
            if (!_isActive[t])
              continue;
            int oo = t * 6;
            double ax = p.mi[oo] * x + p.mi[oo + 1] * y + p.mi[oo + 2];
            double ay = p.mi[oo + 3] * x + p.mi[oo + 4] * y + p.mi[oo + 5];
            if (ax * ax + ay * ay <= 1.0000001 && insidePoly(p.protoPoly[p.proto[t]], ax, ay))
              return t;
          }
        }
      }
    }
    return best;
  }

  // ---------------------------------------------------------------------------------------------
  // affine helpers (2x3, row-major: x' = a x + b y + c, y' = d x + e y + f)

  private static double[] mul(double[] A, double[] B) {
    return new double[]{
        A[0] * B[0] + A[1] * B[3], A[0] * B[1] + A[1] * B[4], A[0] * B[2] + A[1] * B[5] + A[2],
        A[3] * B[0] + A[4] * B[3], A[3] * B[1] + A[4] * B[4], A[3] * B[2] + A[4] * B[5] + A[5]};
  }

  private static double[] inv(double[] T) {
    double det = T[0] * T[4] - T[1] * T[3];
    return new double[]{T[4] / det, -T[1] / det, (T[1] * T[5] - T[2] * T[4]) / det,
        -T[3] / det, T[0] / det, (T[2] * T[3] - T[0] * T[5]) / det};
  }

  private static double[] trot(double ang) {
    double c = Math.cos(ang), s = Math.sin(ang);
    return new double[]{c, -s, 0.0, s, c, 0.0};
  }

  private static double[] ttrans(double tx, double ty) {
    return new double[]{1.0, 0.0, tx, 0.0, 1.0, ty};
  }

  private static double[] ident() {
    return new double[]{1.0, 0.0, 0.0, 0.0, 1.0, 0.0};
  }

  private static double[] tp(double[] M, double[] P) {
    return new double[]{M[0] * P[0] + M[1] * P[1] + M[2], M[3] * P[0] + M[4] * P[1] + M[5]};
  }

  private static double[] pt(double x, double y) {
    return new double[]{x, y};
  }

  private static double[] padd(double[] p, double[] q) {
    return new double[]{p[0] + q[0], p[1] + q[1]};
  }

  private static double[] psub(double[] p, double[] q) {
    return new double[]{p[0] - q[0], p[1] - q[1]};
  }

  private static double[] rotAbout(double[] p, double ang) {
    return mul(ttrans(p[0], p[1]), mul(trot(ang), ttrans(-p[0], -p[1])));
  }

  private static double[] matchSeg(double[] p, double[] q) {
    return new double[]{q[0] - p[0], p[1] - q[1], p[0], q[1] - p[1], q[0] - p[0], p[1]};
  }

  private static double[] matchTwo(double[] p1, double[] q1, double[] p2, double[] q2) {
    return mul(matchSeg(p2, q2), inv(matchSeg(p1, q1)));
  }

  private static double[] intersect(double[] p1, double[] q1, double[] p2, double[] q2) {
    double d = (q2[1] - p2[1]) * (q1[0] - p1[0]) - (q2[0] - p2[0]) * (q1[1] - p1[1]);
    double uA = ((q2[0] - p2[0]) * (p1[1] - p2[1]) - (q2[1] - p2[1]) * (p1[0] - p2[0])) / d;
    return new double[]{p1[0] + uA * (q1[0] - p1[0]), p1[1] + uA * (q1[1] - p1[1])};
  }

  /** affine map taking triangle (s0, s1, s2) onto (d0, d1, d2) */
  private static double[] affineFromTri(double[] s0, double[] s1, double[] s2, double[] d0, double[] d1, double[] d2) {
    double[] S = {s1[0] - s0[0], s2[0] - s0[0], s0[0], s1[1] - s0[1], s2[1] - s0[1], s0[1]};
    double[] D = {d1[0] - d0[0], d2[0] - d0[0], d0[0], d1[1] - d0[1], d2[1] - d0[1], d0[1]};
    return mul(D, inv(S));
  }

  // ---------------------------------------------------------------------------------------------
  // raw tile collection used while building

  static final class Raw {
    java.util.ArrayList proto = new java.util.ArrayList();   // Integer
    java.util.ArrayList m = new java.util.ArrayList();       // double[6]: prototile (raw coords) -> world
    java.util.ArrayList cls = new java.util.ArrayList();     // Integer
    java.util.ArrayList refl = new java.util.ArrayList();    // Boolean
    java.util.ArrayList path = new java.util.ArrayList();    // long[] prefix hashes
    java.util.ArrayList grid = new java.util.ArrayList();    // int[2] (multigrid)
    double[][] protoRaw;                                     // raw prototile polygons
    int nClasses;
    boolean edgeToEdge;

    void add(int q, double[] M, int c, boolean r, long[] h, int[] g) {
      proto.add(Integer.valueOf(q));
      m.add(M);
      cls.add(Integer.valueOf(c));
      refl.add(Boolean.valueOf(r));
      path.add(h);
      grid.add(g);
    }
  }

  private static long[] extendPath(long[] path, long node) {
    long[] r = new long[path.length + 1];
    for (int i = 0; i < path.length; i++)
      r[i] = path[i];
    long prev = (path.length > 0) ? path[path.length - 1] : 0x9E3779B97F4A7C15L;
    r[path.length] = prev * 31L + node * 0x632BE59BD9B4E019L + 0x7F4A7C15L;
    return r;
  }

  // ------------------------------------------------------------------------------------------ hat

  private static double[] hexPt(double x, double y) {
    return new double[]{x + 0.5 * y, HR3 * y};
  }

  private static double[][] hatOutline() {
    return new double[][]{hexPt(0, 0), hexPt(-1, -1), hexPt(0, -2), hexPt(2, -2), hexPt(2, -1), hexPt(4, -2), hexPt(5, -1),
        hexPt(4, 0), hexPt(3, 0), hexPt(2, 2), hexPt(0, 3), hexPt(0, 2), hexPt(-1, 2)};
  }

  static final class HMeta {
    double[][] shape;
    int label;                                        // 0 H, 1 T, 2 P, 3 F
    java.util.ArrayList ts = new java.util.ArrayList();  // double[6]
    java.util.ArrayList gs = new java.util.ArrayList();  // HMeta or Integer leaf (0 H, 1 H1, 2 T, 3 P, 4 F)

    HMeta(double[][] shape, int label) {
      this.shape = shape;
      this.label = label;
    }

    void add(double[] T, Object g) {
      ts.add(T);
      gs.add(g);
    }

    double[][] childShape(int n) {
      Object g = gs.get(n);
      return (g instanceof HMeta) ? ((HMeta) g).shape : hatOutline();
    }

    double[] evalChild(int n, int i) {
      return tp((double[]) ts.get(n), childShape(n)[i]);
    }

    void recentre() {
      double cx = 0, cy = 0;
      for (int i = 0; i < shape.length; i++) {
        cx += shape[i][0];
        cy += shape[i][1];
      }
      cx /= shape.length;
      cy /= shape.length;
      for (int i = 0; i < shape.length; i++)
        shape[i] = new double[]{shape[i][0] - cx, shape[i][1] - cy};
      double[] M = ttrans(-cx, -cy);
      for (int i = 0; i < ts.size(); i++)
        ts.set(i, mul(M, (double[]) ts.get(i)));
    }
  }

  private static HMeta[] hatInit() {
    double[][] hat = hatOutline();
    double[][] hOut = {pt(0, 0), pt(4, 0), pt(4.5, HR3), pt(2.5, 5 * HR3), pt(1.5, 5 * HR3), pt(-0.5, HR3)};
    HMeta H = new HMeta(hOut, 0);
    H.add(matchTwo(hat[5], hat[7], hOut[5], hOut[0]), Integer.valueOf(0));
    H.add(matchTwo(hat[9], hat[11], hOut[1], hOut[2]), Integer.valueOf(0));
    H.add(matchTwo(hat[5], hat[7], hOut[3], hOut[4]), Integer.valueOf(0));
    H.add(mul(ttrans(2.5, HR3), mul(new double[]{-0.5, -HR3, 0, HR3, -0.5, 0}, new double[]{0.5, 0, 0, 0, -0.5, 0})), Integer.valueOf(1));
    double[][] tOut = {pt(0, 0), pt(3, 0), pt(1.5, 3 * HR3)};
    HMeta T = new HMeta(tOut, 1);
    T.add(new double[]{0.5, 0, 0.5, 0, 0.5, HR3}, Integer.valueOf(2));
    double[][] pOut = {pt(0, 0), pt(4, 0), pt(3, 2 * HR3), pt(-1, 2 * HR3)};
    HMeta P = new HMeta(pOut, 2);
    P.add(new double[]{0.5, 0, 1.5, 0, 0.5, HR3}, Integer.valueOf(3));
    P.add(mul(ttrans(0, 2 * HR3), mul(new double[]{0.5, HR3, 0, -HR3, 0.5, 0}, new double[]{0.5, 0, 0, 0, 0.5, 0})), Integer.valueOf(3));
    double[][] fOut = {pt(0, 0), pt(3, 0), pt(3.5, HR3), pt(3, 2 * HR3), pt(-1, 2 * HR3)};
    HMeta F = new HMeta(fOut, 3);
    F.add(new double[]{0.5, 0, 1.5, 0, 0.5, HR3}, Integer.valueOf(4));
    F.add(mul(ttrans(0, 2 * HR3), mul(new double[]{0.5, HR3, 0, -HR3, 0.5, 0}, new double[]{0.5, 0, 0, 0, 0.5, 0})), Integer.valueOf(4));
    return new HMeta[]{H, T, P, F};
  }

  // rule: {parent, edge, shape} or {parentP, vP, parentQ, vQ, shape, edge}; shape codes 0 H 1 T 2 P 3 F, -1 first
  private static final int[][] HAT_RULES = {
      {-1, 0}, {0, 0, 2, 2}, {1, 0, 0, 2}, {2, 0, 2, 2}, {3, 0, 0, 2}, {4, 4, 2, 2}, {0, 4, 3, 3}, {2, 4, 3, 3},
      {4, 1, 3, 2, 3, 0}, {8, 3, 0, 0}, {9, 2, 2, 0}, {10, 2, 0, 0}, {11, 4, 2, 2}, {12, 0, 0, 2}, {13, 0, 3, 3},
      {14, 2, 3, 1}, {15, 3, 0, 4}, {8, 2, 3, 1}, {17, 3, 0, 0}, {18, 2, 2, 0}, {19, 2, 0, 2}, {20, 4, 3, 3},
      {20, 0, 2, 2}, {22, 0, 0, 2}, {23, 4, 3, 3}, {23, 0, 3, 3}, {16, 0, 2, 2}, {9, 4, 0, 2, 1, 2}, {4, 0, 3, 3}};

  private static HMeta hatPatch(HMeta[] s) {
    HMeta ret = new HMeta(new double[0][], -1);
    for (int ri = 0; ri < HAT_RULES.length; ri++) {
      int[] r = HAT_RULES[ri];
      if (r[0] == -1) {
        ret.add(ident(), s[r[1]]);
      } else if (r.length == 4) {
        double[] T = (double[]) ret.ts.get(r[0]);
        double[][] poly = ret.childShape(r[0]);
        double[] P = tp(T, poly[(r[1] + 1) % poly.length]);
        double[] Q = tp(T, poly[r[1]]);
        HMeta ns = s[r[2]];
        double[][] np = ns.shape;
        ret.add(matchTwo(np[r[3]], np[(r[3] + 1) % np.length], P, Q), ns);
      } else {
        double[] TP = (double[]) ret.ts.get(r[0]);
        double[] TQ = (double[]) ret.ts.get(r[2]);
        double[] P = tp(TQ, ret.childShape(r[2])[r[3]]);
        double[] Q = tp(TP, ret.childShape(r[0])[r[1]]);
        HMeta ns = s[r[4]];
        double[][] np = ns.shape;
        ret.add(matchTwo(np[r[5]], np[(r[5] + 1) % np.length], P, Q), ns);
      }
    }
    return ret;
  }

  private static HMeta[] hatMetatiles(HMeta patch) {
    double[] bps1 = patch.evalChild(8, 2);
    double[] bps2 = patch.evalChild(21, 2);
    double[] rbps = tp(rotAbout(bps1, -2.0 * Math.PI / 3.0), bps2);
    double[] p72 = patch.evalChild(7, 2);
    double[] p252 = patch.evalChild(25, 2);
    double[] llc = intersect(bps1, rbps, patch.evalChild(6, 2), p72);
    double[] w = psub(patch.evalChild(6, 2), llc);
    double[][] nH = new double[6][];
    nH[0] = llc;
    nH[1] = bps1;
    w = tp(trot(-Math.PI / 3), w);
    nH[2] = padd(nH[1], w);
    nH[3] = patch.evalChild(14, 2);
    w = tp(trot(-Math.PI / 3), w);
    nH[4] = psub(nH[3], w);
    nH[5] = patch.evalChild(6, 2);
    HMeta newH = new HMeta(nH, 0);
    int[] hc = {0, 9, 16, 27, 26, 6, 1, 8, 10, 15};
    for (int i = 0; i < hc.length; i++)
      newH.add((double[]) patch.ts.get(hc[i]), patch.gs.get(hc[i]));
    double[][] nP = {p72, padd(p72, psub(bps1, llc)), bps1, llc};
    HMeta newP = new HMeta(nP, 2);
    int[] pc = {7, 2, 3, 4, 28};
    for (int i = 0; i < pc.length; i++)
      newP.add((double[]) patch.ts.get(pc[i]), patch.gs.get(pc[i]));
    double[][] nF = {bps2, patch.evalChild(24, 2), patch.evalChild(25, 0), p252, padd(p252, psub(llc, bps1))};
    HMeta newF = new HMeta(nF, 3);
    int[] fc = {21, 20, 22, 23, 24, 25};
    for (int i = 0; i < fc.length; i++)
      newF.add((double[]) patch.ts.get(fc[i]), patch.gs.get(fc[i]));
    double[] AAA = nH[2];
    double[] BBB = padd(nH[1], psub(nH[4], nH[5]));
    double[] CCC = tp(rotAbout(BBB, -Math.PI / 3), AAA);
    HMeta newT = new HMeta(new double[][]{BBB, CCC, AAA}, 1);
    newT.add((double[]) patch.ts.get(11), patch.gs.get(11));
    newH.recentre();
    newP.recentre();
    newF.recentre();
    newT.recentre();
    return new HMeta[]{newH, newT, newP, newF};
  }

  private static void hatWalk(Object g, double[] M, long[] path, Raw raw) {
    if (g instanceof Integer) {
      int code = ((Integer) g).intValue();
      int c = (code == 0 || code == 1) ? 0 : code - 1;  // H, H1 -> H; T, P, F
      boolean r = (M[0] * M[4] - M[1] * M[3]) < 0.0;
      raw.add(0, M, c, r, path, null);
      return;
    }
    HMeta h = (HMeta) g;
    for (int i = 0; i < h.ts.size(); i++) {
      if (raw.m.size() > MAX_TILES)
        return;
      hatWalk(h.gs.get(i), mul(M, (double[]) h.ts.get(i)), extendPath(path, h.label * 64 + i), raw);
    }
  }

  private static Raw buildHat(int levels, int rootIdx) {
    HMeta[] s = hatInit();
    for (int i = 1; i < levels; i++)
      s = hatMetatiles(hatPatch(s));
    Raw raw = new Raw();
    raw.protoRaw = new double[][]{flatten(hatOutline())};
    raw.nClasses = 4;
    raw.edgeToEdge = false;
    hatWalk(s[Math.max(0, Math.min(3, rootIdx))], ident(), new long[0], raw);
    return raw;
  }

  // -------------------------------------------------------------------------------------- spectre

  private static double[][] spectrePoints() {
    double a = 1.0, b = 1.0;
    double ad2 = a * 0.5, as3 = a * HR3, bd2 = b * 0.5, bs3 = b * HR3;
    return new double[][]{pt(0, 0), pt(a, 0), pt(a + ad2, -as3), pt(a + ad2 + bs3, -as3 + bd2), pt(a + ad2 + bs3, -as3 + b + bd2),
        pt(a + a + ad2 + bs3, -as3 + b + bd2), pt(a + a + a + bs3, b + bd2), pt(a + a + a, b + b), pt(a + a + a - bs3, b + b - bd2),
        pt(a + a + ad2 - bs3, as3 + b + b - bd2), pt(a + ad2 - bs3, as3 + b + b - bd2), pt(ad2 - bs3, as3 + b + b - bd2),
        pt(-bs3, b + b - bd2), pt(0, b)};
  }

  private static final String[] SPECTRE_LABELS = {"Gamma", "Delta", "Theta", "Lambda", "Xi", "Pi", "Sigma", "Phi", "Psi"};
  // substitution: for each label (index above), the 8 child labels (-1 = none)
  private static final int[][] SPECTRE_RULES = {
      {5, 1, -1, 2, 6, 4, 7, 0}, // Gamma: Pi Delta null Theta Sigma Xi Phi Gamma
      {4, 1, 4, 7, 6, 5, 7, 0},  // Delta: Xi Delta Xi Phi Sigma Pi Phi Gamma
      {8, 1, 5, 7, 6, 5, 7, 0},  // Theta: Psi Delta Pi Phi Sigma Pi Phi Gamma
      {8, 1, 4, 7, 6, 5, 7, 0},  // Lambda: Psi Delta Xi Phi Sigma Pi Phi Gamma
      {8, 1, 5, 7, 6, 8, 7, 0},  // Xi: Psi Delta Pi Phi Sigma Psi Phi Gamma
      {8, 1, 4, 7, 6, 8, 7, 0},  // Pi: Psi Delta Xi Phi Sigma Psi Phi Gamma
      {4, 1, 4, 7, 6, 5, 3, 0},  // Sigma: Xi Delta Xi Phi Sigma Pi Lambda Gamma
      {8, 1, 8, 7, 6, 5, 7, 0},  // Phi: Psi Delta Psi Phi Sigma Pi Phi Gamma
      {8, 1, 8, 7, 6, 8, 7, 0}}; // Psi: Psi Delta Psi Phi Sigma Psi Phi Gamma

  private static void spectreWalk(int label, int level, double[][] Ts, double[] M, long[] path, Raw raw) {
    if (raw.m.size() > MAX_TILES)
      return;
    if (level == 0) {
      double[][] sp = spectrePoints();
      if (label == 0) {
        // the mystic: two spectres
        raw.add(0, M, 0, false, extendPath(path, 0), null);
        double[] M2 = mul(M, mul(ttrans(sp[8][0], sp[8][1]), trot(Math.PI / 6)));
        raw.add(0, M2, 1, true, extendPath(path, 1), null);
      } else {
        raw.add(0, M, label + 1, false, extendPath(path, 0), null);
      }
      return;
    }
    int[] subs = SPECTRE_RULES[label];
    for (int i = 0; i < 8; i++) {
      if (subs[i] < 0)
        continue;
      spectreWalk(subs[i], level - 1, Ts, mul(M, Ts[i]), extendPath(path, label * 16 + i), raw);
    }
  }

  private static Raw buildSpectre(int levels, int rootIdx) {
    double[][] sp = spectrePoints();
    double[][] quad = {sp[3], sp[5], sp[7], sp[11]};
    // the 8 placement transforms are the same at every level up to the growing quad, so they are
    // recomputed per level; the tree is walked with per-level transforms
    double[][][] TsPerLevel = new double[levels][][];
    double[][] q = quad;
    for (int lv = 0; lv < levels; lv++) {
      double[] R = {-1.0, 0.0, 0.0, 0.0, 1.0, 0.0};
      int[][] tRules = {{60, 3, 1}, {0, 2, 0}, {60, 3, 1}, {60, 3, 1}, {0, 2, 0}, {60, 3, 1}, {-120, 3, 3}};
      double[][] Ts = new double[8][];
      Ts[0] = ident();
      int n = 1;
      int total = 0;
      double[] rot = ident();
      double[][] tq = new double[4][];
      for (int i = 0; i < 4; i++)
        tq[i] = q[i];
      for (int k = 0; k < tRules.length; k++) {
        int ang = tRules[k][0], from = tRules[k][1], to = tRules[k][2];
        total += ang;
        if (ang != 0) {
          rot = trot(total * Math.PI / 180.0);
          for (int i = 0; i < 4; i++)
            tq[i] = tp(rot, q[i]);
        }
        double[] a = tp(Ts[n - 1], q[from]);
        double[] ttt = ttrans(a[0] - tq[to][0], a[1] - tq[to][1]);
        Ts[n++] = mul(ttt, rot);
      }
      for (int i = 0; i < 8; i++)
        Ts[i] = mul(R, Ts[i]);
      double[][] nq = {tp(Ts[6], q[2]), tp(Ts[5], q[1]), tp(Ts[3], q[2]), tp(Ts[0], q[1])};
      TsPerLevel[lv] = Ts;
      q = nq;
    }
    Raw raw = new Raw();
    raw.protoRaw = new double[][]{flatten(sp)};
    raw.nClasses = 10;
    raw.edgeToEdge = true;
    // normalise handedness: an odd number of levels mirrors every tile
    double[] M0 = (levels % 2 == 1) ? new double[]{-1.0, 0.0, 0.0, 0.0, 1.0, 0.0} : ident();
    spectreWalkLevels(Math.max(0, Math.min(8, rootIdx)), levels, TsPerLevel, M0, new long[0], raw);
    return raw;
  }

  private static void spectreWalkLevels(int label, int level, double[][][] TsPerLevel, double[] M, long[] path, Raw raw) {
    if (raw.m.size() > MAX_TILES)
      return;
    if (level == 0) {
      spectreWalk(label, 0, null, M, path, raw);
      return;
    }
    double[][] Ts = TsPerLevel[level - 1];
    int[] subs = SPECTRE_RULES[label];
    for (int i = 0; i < 8; i++) {
      if (subs[i] < 0)
        continue;
      spectreWalkLevels(subs[i], level - 1, TsPerLevel, mul(M, Ts[i]), extendPath(path, label * 16 + i), raw);
    }
  }

  // -------------------------------------------------------------------------------------- penrose

  /** Robinson triangles: {colour, ax, ay, bx, by, cx, cy} plus path */
  private static Raw buildPenrose(int levels, boolean kites) {
    java.util.ArrayList tris = new java.util.ArrayList();
    java.util.ArrayList paths = new java.util.ArrayList();
    for (int i = 0; i < 10; i++) {
      double bx = Math.cos((2 * i - 1) * Math.PI / 10), by = Math.sin((2 * i - 1) * Math.PI / 10);
      double cx = Math.cos((2 * i + 1) * Math.PI / 10), cy = Math.sin((2 * i + 1) * Math.PI / 10);
      if (i % 2 == 0) {
        double tx = bx, ty = by;
        bx = cx;
        by = cy;
        cx = tx;
        cy = ty;
      }
      tris.add(new double[]{0, 0, 0, bx, by, cx, cy});
      paths.add(extendPath(new long[0], i));
    }
    for (int lv = 0; lv < levels; lv++) {
      java.util.ArrayList res = new java.util.ArrayList();
      java.util.ArrayList rp = new java.util.ArrayList();
      for (int k = 0; k < tris.size(); k++) {
        double[] t = (double[]) tris.get(k);
        long[] path = (long[]) paths.get(k);
        double ax = t[1], ay = t[2], bx = t[3], by = t[4], cx = t[5], cy = t[6];
        if (!kites) {
          if (t[0] == 0) {
            double px = ax + (bx - ax) / PHI, py = ay + (by - ay) / PHI;
            res.add(new double[]{0, cx, cy, px, py, bx, by});
            rp.add(extendPath(path, 0));
            res.add(new double[]{1, px, py, cx, cy, ax, ay});
            rp.add(extendPath(path, 1));
          } else {
            double qx = bx + (ax - bx) / PHI, qy = by + (ay - by) / PHI;
            double rx = bx + (cx - bx) / PHI, ry = by + (cy - by) / PHI;
            res.add(new double[]{1, rx, ry, cx, cy, ax, ay});
            rp.add(extendPath(path, 0));
            res.add(new double[]{1, qx, qy, rx, ry, bx, by});
            rp.add(extendPath(path, 1));
            res.add(new double[]{0, rx, ry, qx, qy, ax, ay});
            rp.add(extendPath(path, 2));
          }
        } else {
          // half-kite (colour 0, apex 36 deg) and half-dart (colour 1, apex 108 deg); the whole tile is
          // the triangle and its mirror image across A-B
          if (t[0] == 0) {
            double rx = ax + (bx - ax) / PHI, ry = ay + (by - ay) / PHI;
            double qx = cx + (ax - cx) / PHI, qy = cy + (ay - cy) / PHI;
            res.add(new double[]{0, cx, cy, rx, ry, bx, by});
            rp.add(extendPath(path, 0));
            res.add(new double[]{0, cx, cy, rx, ry, qx, qy});
            rp.add(extendPath(path, 1));
            res.add(new double[]{1, qx, qy, ax, ay, rx, ry});
            rp.add(extendPath(path, 2));
          } else {
            double px = bx + (cx - bx) / PHI, py = by + (cy - by) / PHI;
            res.add(new double[]{0, bx, by, ax, ay, px, py});
            rp.add(extendPath(path, 0));
            res.add(new double[]{1, px, py, cx, cy, ax, ay});
            rp.add(extendPath(path, 1));
          }
        }
        if (res.size() > 2 * MAX_TILES)
          break;
      }
      tris = res;
      paths = rp;
    }
    // pair the mirror halves into whole tiles: rhombs along B-C, kites and darts along A-B
    // (unpaired halves at the patch border are dropped)
    java.util.HashMap table = new java.util.HashMap();
    for (int k = 0; k < tris.size(); k++) {
      double[] t = (double[]) tris.get(k);
      String kb = kites ? keyOf(t[1], t[2]) : keyOf(t[3], t[4]);
      String kc = kites ? keyOf(t[3], t[4]) : keyOf(t[5], t[6]);
      String key = (int) t[0] + ":" + ((kb.compareTo(kc) < 0) ? kb + "|" + kc : kc + "|" + kb);
      Object o = table.get(key);
      if (o == null)
        table.put(key, Integer.valueOf(k));
      else
        table.put(key, new int[]{((Integer) o).intValue(), k});
    }
    Raw raw = new Raw();
    raw.nClasses = 2;
    raw.edgeToEdge = true;
    // canonical prototiles: the first whole tile of each colour, as quadrilateral A B A' C
    double[][] canon = new double[2][];
    java.util.ArrayList pairs = new java.util.ArrayList();
    java.util.Iterator it = table.values().iterator();
    while (it.hasNext()) {
      Object o = it.next();
      if (o instanceof int[])
        pairs.add(o);
    }
    // deterministic order: by the first triangle's index
    int[][] pa = new int[pairs.size()][];
    for (int i = 0; i < pa.length; i++)
      pa[i] = (int[]) pairs.get(i);
    java.util.Arrays.sort(pa, new java.util.Comparator() {
      public int compare(Object x, Object y) {
        int a = Math.min(((int[]) x)[0], ((int[]) x)[1]), b = Math.min(((int[]) y)[0], ((int[]) y)[1]);
        return (a < b) ? -1 : ((a == b) ? 0 : 1);
      }
    });
    double[][] canonTri = new double[2][];
    raw.protoRaw = new double[2][];
    for (int i = 0; i < pa.length; i++) {
      int a = Math.min(pa[i][0], pa[i][1]), b = Math.max(pa[i][0], pa[i][1]);
      double[] t1 = (double[]) tris.get(a), t2 = (double[]) tris.get(b);
      int col = (int) t1[0];
      if (canon[col] == null) {
        canon[col] = kites ? new double[]{t1[1], t1[2], t1[5], t1[6], t1[3], t1[4], t2[5], t2[6]}
            : new double[]{t1[1], t1[2], t1[3], t1[4], t2[1], t2[2], t1[5], t1[6]};
        canonTri[col] = new double[]{t1[1], t1[2], t1[3], t1[4], t1[5], t1[6]};
        raw.protoRaw[col] = canon[col];
      }
      double[] ct = canonTri[col];
      double[] M = affineFromTri(pt(ct[0], ct[1]), pt(ct[2], ct[3]), pt(ct[4], ct[5]), pt(t1[1], t1[2]), pt(t1[3], t1[4]), pt(t1[5], t1[6]));
      boolean r = (M[0] * M[4] - M[1] * M[3]) < 0.0;
      raw.add(col, M, col, r, (long[]) paths.get(a), null);
      if (raw.m.size() > MAX_TILES)
        break;
    }
    // a colour that never formed a whole tile (tiny patches): fall back to its triangle
    for (int c = 0; c < 2; c++) {
      if (raw.protoRaw[c] == null)
        raw.protoRaw[c] = (c == 0) ? raw.protoRaw[1] : raw.protoRaw[0];
    }
    return raw;
  }

  private static String keyOf(double x, double y) {
    return Math.round(x * 1e8) + "," + Math.round(y * 1e8);
  }

  // ------------------------------------------------------------------------------------ multigrid

  private static Raw buildMultigrid(int n, double radius, int seed, double gsum) {
    double[] ex = new double[n], ey = new double[n];
    for (int j = 0; j < n; j++) {
      ex[j] = Math.cos(Math.PI * j / n);
      ey[j] = Math.sin(Math.PI * j / n);
    }
    // offsets from the seed, then shifted so that they sum to gsum (gsum = 0, n = 5: Penrose)
    double[] g = new double[n];
    long s = 0x9E3779B97F4A7C15L ^ (seed * 0xBF58476D1CE4E5B9L);
    for (int j = 0; j < n; j++) {
      s = s * 6364136223846793005L + 1442695040888963407L;
      g[j] = ((s >>> 11) & 0xFFFFFL) / (double) 0x100000L * 0.8 + 0.1;
    }
    // the families are at angles pi j / n; for odd n the family j has the direction of de Bruijn's
    // e^(2 pi i j' / n) up to the sign (-1)^j, so his sum condition is on the signed offsets
    double ssum = 0.0;
    for (int j = 0; j < n; j++)
      ssum += ((n % 2 == 1 && j % 2 == 1) ? -1.0 : 1.0) * g[j];
    double corr = (gsum - ssum) / n;
    for (int j = 0; j < n; j++)
      g[j] += ((n % 2 == 1 && j % 2 == 1) ? -1.0 : 1.0) * corr;
    Raw raw = new Raw();
    int nTypes = n / 2;
    raw.nClasses = nTypes;
    raw.edgeToEdge = true;
    raw.protoRaw = new double[nTypes][];
    for (int k = 1; k <= nTypes; k++) {
      double c = Math.cos(Math.PI * k / n), sn = Math.sin(Math.PI * k / n);
      raw.protoRaw[k - 1] = new double[]{0, 0, 1, 0, 1 + c, sn, c, sn};
    }
    int K = (int) Math.ceil(radius) + 2;
    for (int r = 0; r < n; r++) {
      for (int t = r + 1; t < n; t++) {
        double det = ex[r] * ey[t] - ey[r] * ex[t];
        int diff = t - r;
        int k = Math.min(diff, n - diff);
        double[] proto = raw.protoRaw[k - 1];
        for (int kr = -K; kr <= K; kr++) {
          for (int ks = -K; ks <= K; ks++) {
            double a = kr + g[r], b = ks + g[t];
            double x = (a * ey[t] - b * ey[r]) / det;
            double y = (b * ex[r] - a * ex[t]) / det;
            if (x * x + y * y > radius * radius)
              continue;
            double bxs = 0, bys = 0;
            for (int j = 0; j < n; j++) {
              if (j == r || j == t)
                continue;
              double kj = Math.floor(x * ex[j] + y * ey[j] - g[j]) + 1.0;
              bxs += kj * ex[j];
              bys += kj * ey[j];
            }
            double v00x = bxs + kr * ex[r] + ks * ex[t], v00y = bys + kr * ey[r] + ks * ey[t];
            double v10x = v00x + ex[r], v10y = v00y + ey[r];
            double v01x = v00x + ex[t], v01y = v00y + ey[t];
            double[] M;
            if (diff <= n - diff) {
              // angle at v00 between e_r and e_t is k pi / n: proto (0,0)->v00, (1,0)->v10, (c,s)->v01
              M = affineFromTri(pt(0, 0), pt(1, 0), pt(proto[6], proto[7]), pt(v00x, v00y), pt(v10x, v10y), pt(v01x, v01y));
            } else {
              // obtuse at v00: use v10 as the k pi / n corner, edges -e_r and +e_t
              double v11x = v10x + ex[t], v11y = v10y + ey[t];
              M = affineFromTri(pt(0, 0), pt(1, 0), pt(proto[6], proto[7]), pt(v10x, v10y), pt(v00x, v00y), pt(v11x, v11y));
            }
            boolean rf = (M[0] * M[4] - M[1] * M[3]) < 0.0;
            raw.add(k - 1, M, k - 1, rf, null, new int[]{(int) Math.floor(x), (int) Math.floor(y)});
            if (raw.m.size() > MAX_TILES)
              return raw;
          }
        }
      }
    }
    return raw;
  }

  // --------------------------------------------------------------------------------- patch build

  private static double[] flatten(double[][] pts) {
    double[] r = new double[pts.length * 2];
    for (int i = 0; i < pts.length; i++) {
      r[i * 2] = pts[i][0];
      r[i * 2 + 1] = pts[i][1];
    }
    return r;
  }

  static Patch build(int tiling, int depth, int root, int shape, int order, int seed, double gsum) {
    Raw raw;
    switch (tiling) {
      case TILING_SPECTRE:
        raw = buildSpectre(Math.max(1, Math.min(5, depth)), root);
        break;
      case TILING_PENROSE_RHOMB:
        raw = buildPenrose(Math.max(1, Math.min(10, depth + 3)), false);
        break;
      case TILING_PENROSE_KITE:
        raw = buildPenrose(Math.max(1, Math.min(10, depth + 3)), true);
        break;
      case TILING_MULTIGRID: {
        int n = Math.max(3, Math.min(12, order));
        double rad = 3.0 * Math.max(1, depth);
        double maxRad = Math.sqrt(MAX_TILES / (n * (n - 1) / 2.0 * Math.PI)) * 0.95;
        raw = buildMultigrid(n, Math.min(rad, maxRad), seed, gsum);
        break;
      }
      case TILING_HAT:
      default:
        raw = buildHat(Math.max(1, Math.min(6, depth)), root);
        break;
    }
    Patch p0 = finish(raw, null);
    if (shape != 0 || p0.n < 2)
      return p0;
    // disk: the largest disk around the area centroid that the patch covers completely, plus every
    // tile reaching into it; the disk becomes the unit disk
    double ax = 0, ay = 0, aw = 0;
    for (int i = 0; i < p0.n; i++) {
      double w = p0.protoArea[p0.proto[i]] * p0.scale[i] * p0.scale[i];
      ax += w * p0.cx[i];
      ay += w * p0.cy[i];
      aw += w;
    }
    ax /= aw;
    ay /= aw;
    double minScale = 1e300;
    for (int i = 0; i < p0.n; i++)
      minScale = Math.min(minScale, p0.scale[i]);
    if (tiling == TILING_HAT || tiling == TILING_SPECTRE) {
      // the supertiles are irregular: climb to the centre of the largest covered disk
      double best = inscribedRadius(p0, ax, ay, 360, minScale, 0.0);
      double stepC = 0.25;
      while (stepC > minScale) {
        boolean moved = false;
        for (int k = 0; k < 8; k++) {
          double bx = ax + stepC * Math.cos(k * Math.PI / 4), by = ay + stepC * Math.sin(k * Math.PI / 4);
          double r = inscribedRadius(p0, bx, by, 360, minScale, best);
          if (r > best) {
            best = r;
            ax = bx;
            ay = by;
            moved = true;
          }
        }
        if (!moved)
          stepC *= 0.5;
      }
    }
    double rin = inscribedRadius(p0, ax, ay, 1440, 0.2 * minScale, 0.0);
    if (rin <= 0.0)
      return p0;
    Raw sub = new Raw();
    sub.protoRaw = raw.protoRaw;
    sub.nClasses = raw.nClasses;
    sub.edgeToEdge = raw.edgeToEdge;
    for (int i = 0; i < p0.n; i++) {
      double d = Math.sqrt((p0.cx[i] - ax) * (p0.cx[i] - ax) + (p0.cy[i] - ay) * (p0.cy[i] - ay));
      if (d - p0.scale[i] < rin) {
        sub.proto.add(raw.proto.get(i));
        sub.m.add(raw.m.get(i));
        sub.cls.add(raw.cls.get(i));
        sub.refl.add(raw.refl.get(i));
        sub.path.add(raw.path.get(i));
        sub.grid.add(raw.grid.get(i));
      }
    }
    return finish(sub, new double[]{p0.normX + ax * p0.normR, p0.normY + ay * p0.normR, rin * p0.normR});
  }

  /** is (x, y) inside some tile of the patch (all tiles, tested with a tiny two-sided jitter) */
  private static boolean covered(Patch p, double x, double y) {
    int gx = (int) Math.floor((x - p.gx0) / p.gcell);
    int gy = (int) Math.floor((y - p.gy0) / p.gcell);
    for (int dy = -1; dy <= 1; dy++) {
      int cy = gy + dy;
      if (cy < 0 || cy >= p.gny)
        continue;
      for (int dx = -1; dx <= 1; dx++) {
        int cx = gx + dx;
        if (cx < 0 || cx >= p.gnx)
          continue;
        int cell = cy * p.gnx + cx;
        for (int k = p.gstart[cell]; k < p.gstart[cell + 1]; k++) {
          int t = p.gidx[k];
          int o = t * 6;
          for (int j = 0; j < 2; j++) {
            double jx = x + ((j == 0) ? 1e-9 : -0.7e-9), jy = y + ((j == 0) ? 0.6e-9 : -1e-9);
            double lx = p.mi[o] * jx + p.mi[o + 1] * jy + p.mi[o + 2];
            double ly = p.mi[o + 3] * jx + p.mi[o + 4] * jy + p.mi[o + 5];
            if (lx * lx + ly * ly <= 1.0000001 && insidePoly(p.protoPoly[p.proto[t]], lx, ly))
              return true;
          }
        }
      }
    }
    return false;
  }

  /**
   * radius of the largest disk around (cx, cy) covered by the patch, by marching rays; gives up (returning
   * a value <= floor) as soon as the radius is known to be at most floor
   */
  private static double inscribedRadius(Patch p, double cx, double cy, int rays, double step, double floor) {
    double best = 4.0;
    for (int k = 0; k < rays; k++) {
      double a = (k + 0.3819660113) * 2.0 * Math.PI / rays;
      double ca = Math.cos(a), sa = Math.sin(a);
      for (double r = 0.0; r < best; r += step) {
        if (!covered(p, cx + r * ca, cy + r * sa)) {
          best = r;
          break;
        }
      }
      if (best - step <= floor)
        return 0.0;
    }
    return Math.max(0.0, best - step);
  }

  /** normalise prototiles (area centroid at 0, max radius 1) and the patch (centre 0, radius 1) */
  private static Patch finish(Raw raw, double[] norm) {
    Patch p = new Patch();
    int nP = raw.protoRaw.length;
    p.nProto = nP;
    p.protoPoly = new double[nP][];
    p.protoTri = new double[nP][];
    p.protoTriCum = new double[nP][];
    p.protoArea = new double[nP];
    double[][] D = new double[nP][];   // normalized prototile -> raw prototile
    for (int q = 0; q < nP; q++) {
      double[] poly = raw.protoRaw[q];
      int n = poly.length / 2;
      // orientation: counter-clockwise
      double a2 = 0, cx = 0, cy = 0;
      for (int i = 0; i < n; i++) {
        int j = (i + 1) % n;
        double cr = poly[i * 2] * poly[j * 2 + 1] - poly[j * 2] * poly[i * 2 + 1];
        a2 += cr;
        cx += (poly[i * 2] + poly[j * 2]) * cr;
        cy += (poly[i * 2 + 1] + poly[j * 2 + 1]) * cr;
      }
      cx /= (3.0 * a2);
      cy /= (3.0 * a2);
      double rmax = 0;
      for (int i = 0; i < n; i++)
        rmax = Math.max(rmax, Math.sqrt((poly[i * 2] - cx) * (poly[i * 2] - cx) + (poly[i * 2 + 1] - cy) * (poly[i * 2 + 1] - cy)));
      double[] np = new double[n * 2];
      boolean ccw = a2 > 0;
      for (int i = 0; i < n; i++) {
        int s = ccw ? i : (n - 1 - i);
        np[i * 2] = (poly[s * 2] - cx) / rmax;
        np[i * 2 + 1] = (poly[s * 2 + 1] - cy) / rmax;
      }
      p.protoPoly[q] = np;
      D[q] = new double[]{rmax, 0, cx, 0, rmax, cy};
      double[] tri = earClip(np);
      p.protoTri[q] = tri;
      int nt = tri.length / 6;
      double[] cum = new double[nt];
      double acc = 0;
      for (int t = 0; t < nt; t++) {
        int o = t * 6;
        acc += Math.abs((tri[o + 2] - tri[o]) * (tri[o + 5] - tri[o + 1]) - (tri[o + 4] - tri[o]) * (tri[o + 3] - tri[o + 1])) * 0.5;
        cum[t] = acc;
      }
      p.protoTriCum[q] = cum;
      p.protoArea[q] = acc;
    }
    int n = raw.m.size();
    p.n = n;
    p.proto = new int[n];
    p.m = new double[n * 6];
    p.mi = new double[n * 6];
    p.cx = new double[n];
    p.cy = new double[n];
    p.scale = new double[n];
    p.cls = new int[n];
    p.refl = new boolean[n];
    p.ang = new double[n];
    p.rnd = new double[n];
    p.nClasses = raw.nClasses;
    p.edgeToEdge = raw.edgeToEdge;
    boolean hasPaths = raw.path.size() > 0 && raw.path.get(0) != null;
    p.sup = hasPaths ? new long[n][] : null;
    p.sx = new int[n];
    p.sy = new int[n];
    double[][] Mraw = new double[n][];
    double mx = 0, my = 0;
    for (int i = 0; i < n; i++) {
      int q = ((Integer) raw.proto.get(i)).intValue();
      double[] M = mul((double[]) raw.m.get(i), D[q]);
      Mraw[i] = M;
      mx += M[2];
      my += M[5];
    }
    mx /= Math.max(1, n);
    my /= Math.max(1, n);
    double R = 0;
    for (int i = 0; i < n; i++) {
      double[] M = Mraw[i];
      double sc = Math.sqrt(Math.abs(M[0] * M[4] - M[1] * M[3]));
      R = Math.max(R, Math.sqrt((M[2] - mx) * (M[2] - mx) + (M[5] - my) * (M[5] - my)) + sc);
    }
    if (R <= 0)
      R = 1;
    if (norm != null) {
      mx = norm[0];
      my = norm[1];
      R = norm[2];
    }
    p.normX = mx;
    p.normY = my;
    p.normR = R;
    double[] N = {1.0 / R, 0, -mx / R, 0, 1.0 / R, -my / R};
    for (int i = 0; i < n; i++) {
      double[] M = mul(N, Mraw[i]);
      for (int k = 0; k < 6; k++)
        p.m[i * 6 + k] = M[k];
      double[] Mi = inv(M);
      for (int k = 0; k < 6; k++)
        p.mi[i * 6 + k] = Mi[k];
      p.proto[i] = ((Integer) raw.proto.get(i)).intValue();
      p.cx[i] = M[2];
      p.cy[i] = M[5];
      double det = M[0] * M[4] - M[1] * M[3];
      p.scale[i] = Math.sqrt(Math.abs(det));
      p.cls[i] = ((Integer) raw.cls.get(i)).intValue();
      p.refl[i] = ((Boolean) raw.refl.get(i)).booleanValue();
      double a = Math.atan2(M[3], M[0]) / (2.0 * Math.PI);
      p.ang[i] = a - Math.floor(a);
      long h = Double.doubleToLongBits(Math.round(M[2] * 1e7) * 1.0) * 31L + Double.doubleToLongBits(Math.round(M[5] * 1e7) * 1.0);
      p.rnd[i] = hash01(h);
      if (hasPaths)
        p.sup[i] = (long[]) raw.path.get(i);
      int[] gg = (int[]) raw.grid.get(i);
      if (gg != null) {
        p.sx[i] = gg[0];
        p.sy[i] = gg[1];
      }
    }
    // lookup grid over tile centres, cell = largest tile diameter
    double cell = 0;
    for (int i = 0; i < n; i++)
      cell = Math.max(cell, 2.0 * p.scale[i]);
    if (cell <= 0)
      cell = 1;
    double x0 = 1e300, y0 = 1e300, x1 = -1e300, y1 = -1e300;
    for (int i = 0; i < n; i++) {
      x0 = Math.min(x0, p.cx[i]);
      y0 = Math.min(y0, p.cy[i]);
      x1 = Math.max(x1, p.cx[i]);
      y1 = Math.max(y1, p.cy[i]);
    }
    p.gx0 = x0 - cell;
    p.gy0 = y0 - cell;
    p.gcell = cell;
    p.gnx = (int) Math.ceil((x1 - x0 + 2 * cell) / cell) + 1;
    p.gny = (int) Math.ceil((y1 - y0 + 2 * cell) / cell) + 1;
    int nc = p.gnx * p.gny;
    int[] count = new int[nc + 1];
    int[] cellOf = new int[n];
    for (int i = 0; i < n; i++) {
      int gx = (int) Math.floor((p.cx[i] - p.gx0) / cell);
      int gy = (int) Math.floor((p.cy[i] - p.gy0) / cell);
      cellOf[i] = gy * p.gnx + gx;
      count[cellOf[i] + 1]++;
    }
    for (int c = 0; c < nc; c++)
      count[c + 1] += count[c];
    p.gstart = count;
    p.gidx = new int[n];
    int[] fillp = new int[nc];
    for (int i = 0; i < n; i++) {
      int c = cellOf[i];
      p.gidx[count[c] + fillp[c]++] = i;
    }
    return p;
  }

  /** ear-clipping triangulation of a simple counter-clockwise polygon (flat x y list) */
  private static double[] earClip(double[] poly) {
    int n = poly.length / 2;
    int[] idx = new int[n];
    for (int i = 0; i < n; i++)
      idx[i] = i;
    int m = n;
    double[] out = new double[(n - 2) * 6];
    int o = 0;
    int guard = 0;
    int i = 0;
    while (m > 3 && guard < 10000) {
      guard++;
      int ia = idx[(i + m - 1) % m], ib = idx[i % m], ic = idx[(i + 1) % m];
      double ax = poly[ia * 2], ay = poly[ia * 2 + 1], bx = poly[ib * 2], by = poly[ib * 2 + 1], cx = poly[ic * 2], cy = poly[ic * 2 + 1];
      double cr = (bx - ax) * (cy - ay) - (by - ay) * (cx - ax);
      boolean ear = cr > 1e-12;
      if (ear) {
        for (int k = 0; k < m && ear; k++) {
          int iv = idx[k];
          if (iv == ia || iv == ib || iv == ic)
            continue;
          double px = poly[iv * 2], py = poly[iv * 2 + 1];
          double d1 = (bx - ax) * (py - ay) - (by - ay) * (px - ax);
          double d2 = (cx - bx) * (py - by) - (cy - by) * (px - bx);
          double d3 = (ax - cx) * (py - cy) - (ay - cy) * (px - cx);
          if (d1 >= -1e-12 && d2 >= -1e-12 && d3 >= -1e-12)
            ear = false;
        }
      }
      if (ear) {
        out[o++] = ax;
        out[o++] = ay;
        out[o++] = bx;
        out[o++] = by;
        out[o++] = cx;
        out[o++] = cy;
        int pos = i % m;
        for (int k = pos; k < m - 1; k++)
          idx[k] = idx[k + 1];
        m--;
        i = (pos == 0) ? 0 : pos - 1;
      } else {
        i++;
      }
    }
    if (m == 3) {
      for (int k = 0; k < 3; k++) {
        out[o++] = poly[idx[k] * 2];
        out[o++] = poly[idx[k] * 2 + 1];
      }
    }
    if (o < out.length) {
      double[] r = new double[o];
      for (int k = 0; k < o; k++)
        r[k] = out[k];
      return r;
    }
    return out;
  }

  // ---------------------------------------------------------------------------------------------

  @Override
  public String getName() {
    return "aperiodic_tiles";
  }

  @Override
  public String[] getParameterNames() {
    return paramNames;
  }

  @Override
  public Object[] getParameterValues() {
    return new Object[]{
        Integer.valueOf(tiling),
        Integer.valueOf(depth),
        Integer.valueOf(root),
        Integer.valueOf(patch),
        Integer.valueOf(order),
        Integer.valueOf(seed),
        Double.valueOf(grid_sum),
        Integer.valueOf(mode),
        Double.valueOf(size),
        Double.valueOf(rotate),
        Double.valueOf(clip),
        Double.valueOf(gap),
        Double.valueOf(edges),
        Double.valueOf(curve),
        Integer.valueOf(tile_clip),
        Integer.valueOf(direct_color),
        Integer.valueOf(dc_level),
        Double.valueOf(dc_scale),
        Double.valueOf(dc_offset),
        Integer.valueOf(dc_wrap),
        Double.valueOf(dc_blend)};
  }

  @Override
  public void setParameter(String pName, double pValue) {
    if (PARAM_TILING.equalsIgnoreCase(pName))
      tiling = limitIntVal(Tools.FTOI(pValue), TILING_HAT, TILING_MULTIGRID);
    else if (PARAM_DEPTH.equalsIgnoreCase(pName))
      depth = limitIntVal(Tools.FTOI(pValue), 1, 8);
    else if (PARAM_ROOT.equalsIgnoreCase(pName))
      root = limitIntVal(Tools.FTOI(pValue), 0, 8);
    else if (PARAM_PATCH.equalsIgnoreCase(pName))
      patch = limitIntVal(Tools.FTOI(pValue), 0, 1);
    else if (PARAM_ORDER.equalsIgnoreCase(pName))
      order = limitIntVal(Tools.FTOI(pValue), 3, 12);
    else if (PARAM_SEED.equalsIgnoreCase(pName))
      seed = Tools.FTOI(pValue);
    else if (PARAM_GRID_SUM.equalsIgnoreCase(pName))
      grid_sum = pValue;
    else if (PARAM_MODE.equalsIgnoreCase(pName))
      mode = limitIntVal(Tools.FTOI(pValue), MODE_FOLD, MODE_MAP);
    else if (PARAM_SIZE.equalsIgnoreCase(pName))
      size = (Math.abs(pValue) < 1e-9) ? 1e-9 : pValue;
    else if (PARAM_ROTATE.equalsIgnoreCase(pName))
      rotate = pValue;
    else if (PARAM_CLIP.equalsIgnoreCase(pName))
      clip = limitVal(pValue, 0.0, 1.0);
    else if (PARAM_GAP.equalsIgnoreCase(pName))
      gap = limitVal(pValue, -0.5, 0.95);
    else if (PARAM_EDGES.equalsIgnoreCase(pName))
      edges = limitVal(pValue, 0.0, 1.0);
    else if (PARAM_CURVE.equalsIgnoreCase(pName))
      curve = limitVal(pValue, -1.0, 1.0);
    else if (PARAM_TILE_CLIP.equalsIgnoreCase(pName))
      tile_clip = limitIntVal(Tools.FTOI(pValue), 0, 2);
    else if (PARAM_DIRECT_COLOR.equalsIgnoreCase(pName))
      direct_color = limitIntVal(Tools.FTOI(pValue), DC_OFF, DC_MAX);
    else if (PARAM_DC_LEVEL.equalsIgnoreCase(pName))
      dc_level = limitIntVal(Tools.FTOI(pValue), 0, 20);
    else if (PARAM_DC_SCALE.equalsIgnoreCase(pName))
      dc_scale = pValue;
    else if (PARAM_DC_OFFSET.equalsIgnoreCase(pName))
      dc_offset = pValue;
    else if (PARAM_DC_WRAP.equalsIgnoreCase(pName))
      dc_wrap = limitIntVal(Tools.FTOI(pValue), 0, 3);
    else if (PARAM_DC_BLEND.equalsIgnoreCase(pName))
      dc_blend = limitVal(pValue, 0.0, 1.0);
    else
      throw new IllegalArgumentException(pName);
  }

  @Override
  public VariationFuncType[] getVariationTypes() {
    return new VariationFuncType[]{VariationFuncType.VARTYPE_2D, VariationFuncType.VARTYPE_DC};
  }
}
