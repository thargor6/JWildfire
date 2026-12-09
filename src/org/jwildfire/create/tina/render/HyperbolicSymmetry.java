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

import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.jwildfire.create.tina.base.Flame;
import org.jwildfire.create.tina.base.HyperbolicView;
import org.jwildfire.create.tina.base.PostSymmetryType;

/**
 * Hyperbolic post symmetry: the regular tiling {p, q} of the hyperbolic plane (regular p-gons, q at every
 * vertex, (p - 2)(q - 2) > 4), as in Escher's Circle Limit prints.
 *
 * The geometry is computed in the Poincare disk (|z| < 1). The picture is shown in one of three conformal
 * models (HyperbolicView), in "view" coordinates u = (local frame) / Distance, where the local frame is centred
 * on the post symmetry centre and turned by the post symmetry rotation:
 * <ul>
 * <li>DISK: u = z (the disk has radius Distance)</li>
 * <li>HALF_PLANE: u = -i z / (1 - z), the half-plane Im u < 1/2 (the disk centre is at u = 0, the
 * boundary point z = 1 is at infinity). JWildfire's y axis points down on the screen, so the boundary line is
 * below the centre and the tiles grow upwards, as in the usual pictures of the upper half-plane.</li>
 * <li>BAND: u = artanh z, the strip |Im u| < pi / 4 (z = -1 and z = 1 at the two ends)</li>
 * </ul>
 * All three have derivative 1 at z = 0, so the central tile has the same size in each. The flame, in view
 * coordinates, is the motif of the central tile: it is taken to the disk with the inverse map, copied there and
 * mapped back. Points outside the model's domain are not plotted.
 *
 * The symmetries are Moebius maps of the disk:
 * <ul>
 * <li>a: rotation by 2 pi / p about the centre</li>
 * <li>b: half turn about the midpoint m of the central tile's first edge (on the positive real axis)</li>
 * <li>HYPERBOLIC_M only: the mirror z -> conj(z), through m and the centre</li>
 * </ul>
 * a and b generate the orientation-preserving symmetry group of the tiling (the rotation group of the
 * (2, p, q) triangle group); with the mirror it is the full reflection group *2pq.
 *
 * Moebius pan: the whole tiling (the central copy included) is moved by the hyperbolic translation
 * P(z) = (z + a) / (conj(a) z + 1), a = tanh(d / 2) e^(i theta), d = Pan * 2 OM (OM = distance from a tile
 * centre to an edge midpoint, so Pan = 1 moves by one tile) and theta = Pan angle. Animating Pan scrolls the
 * tiling through the hyperbolic plane. Copies are P g h, so the tile maps below already contain P.
 *
 * Every tile is P g(T) for the central tile T; the tiles are found breadth first through edge neighbours
 * g o a^k o b, starting at the tile under the most prominent point of the view, and kept while they are bigger
 * than half a pixel in the view. A copy is tile map o h, h in the stabiliser of T (the p rotations, also the
 * p mirrors for HYPERBOLIC_M). Tiles are chosen with probability proportional to their area in the view
 * (integrated over the tile with a 4 x 4 Gauss-Legendre rule per sector), so every copy gets on average the
 * same density of points as the flame itself and small tiles are not brighter than big ones. (Within a tile the
 * points follow the map: where a copy is squeezed, e.g. its side towards the rim, its points lie closer.)
 *
 * Geometry of the central tile (Schwarz triangle O, M, V with angles pi/p, pi/2, pi/q): cosh OM =
 * cos(pi/q) / sin(pi/p), cosh OV = cot(pi/p) cot(pi/q); a hyperbolic distance d is at Euclidean radius
 * tanh(d / 2) in the disk. The edge through M is the circle orthogonal to the unit circle with centre
 * (1 + m^2) / (2m) and radius (1 - m^2) / (2m).
 */
public class HyperbolicSymmetry implements RandomCopySymmetry {
  private static final int MAX_TILES = 300000;
  private static final int MAX_VISITED = 2000000;
  private static final int MAX_FOLD_STEPS = 400;

  public static final int VIEW_DISK = 0, VIEW_HALF_PLANE = 1, VIEW_BAND = 2;

  private final int p, q;
  private final boolean mirrors;
  private final double R, cx, cy, cosr, sinr;
  private final int view;
  /** pan: a of P(z) = (z + a) / (conj(a) z + 1) */
  private final double panRe, panIm;
  private final int plotsPerSample;
  /** per copy-map: {Ar, Ai, Br, Bi, Cr, Ci, Dr, Di} and flip; f(z) = (A w + B) / (C w + D), w = flip ? conj(z) : z */
  private final double[] tileMaps;
  private final double[] cumWeight;
  private final int tileCount;
  private final double[][] stabMaps;
  private final boolean[] stabFlip;
  private final double totalWeight;
  /** central tile: edge midpoint radius and the edge circles */
  private final double rM, rV, edgeCentre, edgeRadius, om;
  /** points on the central tile's boundary (disk), for the bounds of the tiles in the view */
  private final double[] outlineX, outlineY;
  /** quadrature nodes and weights over the central tile (disk), for the tile areas in the view */
  private final double[] quadX, quadY, quadW;
  /** area of the central tile in the view (the motif's tile), in the units of the tile weights */
  private final double centralWeight;

  private static final Map<String, HyperbolicSymmetry> cache = new LinkedHashMap<String, HyperbolicSymmetry>(8, 0.75f, true) {
    private static final long serialVersionUID = 1L;

    @Override
    protected boolean removeEldestEntry(Map.Entry<String, HyperbolicSymmetry> pEldest) {
      return size() > 3;
    }
  };

  /** p and q made valid: p, q >= 3 and (p - 2)(q - 2) > 4 (q is raised if needed) */
  public static int[] validPQ(int pP, int pQ) {
    int p = Math.max(3, Math.min(24, pP));
    int q = Math.max(3, Math.min(24, pQ));
    while ((p - 2) * (q - 2) <= 4) {
      q++;
    }
    return new int[] { p, q };
  }

  /** the view model as a number (VIEW_DISK, VIEW_HALF_PLANE, VIEW_BAND) */
  public static int viewIndex(HyperbolicView pView) {
    if (pView == HyperbolicView.HALF_PLANE) {
      return VIEW_HALF_PLANE;
    }
    if (pView == HyperbolicView.BAND) {
      return VIEW_BAND;
    }
    return VIEW_DISK;
  }

  /** hyperbolic distance from a tile centre to an edge midpoint (half the distance between neighbouring tile centres) */
  public static double centreToEdge(int pP, int pQ) {
    return acosh(Math.cos(Math.PI / pQ) / Math.sin(Math.PI / pP));
  }

  /** the pan a = tanh(d / 2) e^(i theta), d = pan * 2 OM, as {re, im} */
  public static double[] panVector(int pP, int pQ, double pPan, double pPanAngleDeg) {
    double d = pPan * 2.0 * centreToEdge(pP, pQ);
    double t = Math.tanh(0.5 * d), a = Math.toRadians(pPanAngleDeg);
    return new double[] { t * Math.cos(a), t * Math.sin(a) };
  }

  public static HyperbolicSymmetry get(Flame pFlame, int pImageWidth, int pImageHeight) {
    double[] box = RandomCopySymmetry.localViewBox(pFlame, pImageWidth, pImageHeight);
    double ppu = pFlame.getPixelsPerUnit() * pFlame.getCamZoom() * pFlame.getPixelsPerUnitScale();
    String key = String.format(Locale.US, "%s|%d|%d|%.12g|%.12g|%.12g|%.12g|%.12g|%.12g|%.12g|%.12g|%.12g|%d|%s|%.12g|%.12g", pFlame.getPostSymmetryType(), pFlame.getPostSymmetryHyperP(),
        pFlame.getPostSymmetryHyperQ(), pFlame.getPostSymmetryDistance(), pFlame.getPostSymmetryRotation(), pFlame.getPostSymmetryCentreX(), pFlame.getPostSymmetryCentreY(), box[0], box[1], box[2],
        box[3], ppu, RandomCopySymmetry.plotsPerSample(pFlame), pFlame.getPostSymmetryHyperView(), pFlame.getPostSymmetryPan(), pFlame.getPostSymmetryPanAngle());
    synchronized (cache) {
      HyperbolicSymmetry h = cache.get(key);
      if (h == null) {
        h = new HyperbolicSymmetry(pFlame, box, ppu);
        cache.put(key, h);
      }
      return h;
    }
  }

  private HyperbolicSymmetry(Flame pFlame, double[] pBox, double pPixelsPerUnit) {
    int[] pq = validPQ(pFlame.getPostSymmetryHyperP(), pFlame.getPostSymmetryHyperQ());
    p = pq[0];
    q = pq[1];
    mirrors = pFlame.getPostSymmetryType() == PostSymmetryType.HYPERBOLIC_M;
    double d = Math.abs(pFlame.getPostSymmetryDistance());
    R = d < 1.0e-3 ? 1.0e-3 : d;
    cx = pFlame.getPostSymmetryCentreX();
    cy = pFlame.getPostSymmetryCentreY();
    double rot = Math.toRadians(pFlame.getPostSymmetryRotation());
    cosr = Math.cos(rot);
    sinr = Math.sin(rot);
    view = viewIndex(pFlame.getPostSymmetryHyperView());
    double[] a = panVector(p, q, pFlame.getPostSymmetryPan(), pFlame.getPostSymmetryPanAngle());
    panRe = a[0];
    panIm = a[1];
    plotsPerSample = RandomCopySymmetry.plotsPerSample(pFlame);

    om = centreToEdge(p, q);
    double ov = acosh(1.0 / (Math.tan(Math.PI / p) * Math.tan(Math.PI / q)));
    rM = Math.tanh(om / 2.0);
    rV = Math.tanh(ov / 2.0);
    edgeCentre = (1.0 + rM * rM) / (2.0 * rM);
    edgeRadius = (1.0 - rM * rM) / (2.0 * rM);
    // the boundary of the central tile, 8 points per edge (vertices included): in direction t it is at the
    // nearer intersection with the circle of the edge facing t
    int perEdge = 8;
    outlineX = new double[p * perEdge];
    outlineY = new double[p * perEdge];
    for (int k = 0; k < p; k++) {
      for (int j = 0; j < perEdge; j++) {
        double t = 2.0 * Math.PI * k / p + Math.PI / p * (2.0 * j / perEdge - 1.0);
        double c = Math.cos(t - 2.0 * Math.PI * k / p);
        double disc = edgeCentre * edgeCentre * c * c - (edgeCentre * edgeCentre - edgeRadius * edgeRadius);
        double r = edgeCentre * c - Math.sqrt(Math.max(0.0, disc));
        outlineX[k * perEdge + j] = r * Math.cos(t);
        outlineY[k * perEdge + j] = r * Math.sin(t);
      }
    }

    // Gauss-Legendre 4 x 4 in (angle, radius) on each of the p sectors of the central tile
    double[] gx = { -0.8611363115940526, -0.3399810435848563, 0.3399810435848563, 0.8611363115940526 };
    double[] gw = { 0.3478548451374538, 0.6521451548625461, 0.6521451548625461, 0.3478548451374538 };
    quadX = new double[16 * p];
    quadY = new double[16 * p];
    quadW = new double[16 * p];
    int qn = 0;
    for (int k = 0; k < p; k++) {
      double t0 = 2.0 * Math.PI * k / p, half = Math.PI / p;
      for (int i = 0; i < 4; i++) {
        double t = t0 + half * gx[i];
        double c = Math.cos(t - t0);
        double disc = edgeCentre * edgeCentre * c * c - (edgeCentre * edgeCentre - edgeRadius * edgeRadius);
        double rb = edgeCentre * c - Math.sqrt(Math.max(0.0, disc));
        for (int j = 0; j < 4; j++) {
          double r = 0.5 * rb * (gx[j] + 1.0);
          quadX[qn] = r * Math.cos(t);
          quadY[qn] = r * Math.sin(t);
          quadW[qn] = gw[i] * half * gw[j] * 0.5 * rb * r;
          qn++;
        }
      }
    }
    centralWeight = tileWeight(new double[] { 1, 0, 0, 0, 0, 0, 1, 0 });

    // generators
    double[] T = { 1, 0, rM, 0, rM, 0, 1, 0 }, Ti = { 1, 0, -rM, 0, -rM, 0, 1, 0 }, H = { -1, 0, 0, 0, 0, 0, 1, 0 };
    double[] B = mul(T, mul(H, Ti));
    // stabiliser of the central tile
    int ns = mirrors ? 2 * p : p;
    stabMaps = new double[ns][];
    stabFlip = new boolean[ns];
    for (int k = 0; k < p; k++) {
      stabMaps[k] = rotation(2.0 * Math.PI * k / p);
      stabFlip[k] = false;
      if (mirrors) {
        stabMaps[p + k] = stabMaps[k];
        stabFlip[p + k] = true;
      }
    }
    // neighbour steps a^k o b
    double[][] steps = new double[p][];
    for (int k = 0; k < p; k++) {
      steps[k] = mul(rotation(2.0 * Math.PI * k / p), B);
    }
    double[] P = { 1, 0, panRe, panIm, panRe, -panIm, 1, 0 };
    normalise(P);

    // the view in view coordinates
    double vx0 = pBox[0] / R, vx1 = pBox[1] / R, vy0 = pBox[2] / R, vy1 = pBox[3] / R;
    double rPix = R * (pPixelsPerUnit > 1.0e-12 ? pPixelsPerUnit : 1.0e-12);
    double minScale = 0.5 / (rPix * Math.max(rV, 1.0e-6));
    // children smaller than this are not followed; outside the disk model tiles can grow again beyond small
    // ones, so the search goes a little further there
    double followScale = view == VIEW_DISK ? minScale : 0.5 * minScale;
    // the search stays in a square around the view (the half-plane and band models are unbounded)
    double W = Math.max(Math.max(Math.abs(vx0), Math.abs(vx1)), Math.max(Math.abs(vy0), Math.abs(vy1)));
    double region = 3.0 * W + 2.0;

    // start: the tile under the point of the view where the tiles are largest
    double[] start = P;
    double[] t = startPoint(vx0, vx1, vy0, vy1);
    double[] z = new double[2];
    if (t != null && fromView(view, t[0], t[1], z)) {
      // P^-1(z) = (z - a) / (1 - conj(a) z)
      double[] w = apply(new double[] { 1, 0, -panRe, -panIm, -panRe, panIm, 1, 0 }, false, z[0], z[1]);
      double[] g0 = fold(steps, w[0], w[1]);
      if (g0 != null) {
        start = mul(P, g0);
        normalise(start);
      }
    }

    double[] maps = new double[1024 * 8];
    double[] weights = new double[1024];
    int n = 0;
    Set<CentreKey> seen = new HashSet<CentreKey>();
    double[][] queue = new double[1024][];
    int qh = 0, qt = 0;
    queue[qt++] = start;
    double[] s0 = apply(start, false, 0.0, 0.0);
    seen.add(key(s0[0], s0[1]));
    int visited = 0;
    double[] vb = new double[4];
    while (qh < qt && visited < MAX_VISITED) {
      double[] g = queue[qh];
      queue[qh++] = null;
      visited++;
      // store if it may be visible
      viewBounds(g, vb);
      if (n < MAX_TILES && vb[1] >= vx0 && vb[0] <= vx1 && vb[3] >= vy0 && vb[2] <= vy1) {
        if (n == weights.length) {
          weights = Arrays.copyOf(weights, n * 2);
          maps = Arrays.copyOf(maps, n * 16);
        }
        System.arraycopy(g, 0, maps, n * 8, 8);
        weights[n] = tileWeight(g);
        n++;
      }
      for (int k = 0; k < p; k++) {
        double[] h = mul(g, steps[k]);
        normalise(h);
        double[] c = apply(h, false, 0.0, 0.0);
        if (viewScale(view, c[0], c[1]) < followScale) {
          continue;
        }
        if (seen.add(key(c[0], c[1]))) {
          viewBounds(h, vb);
          if (vb[1] < -region || vb[0] > region || vb[3] < -region || vb[2] > region) {
            continue;
          }
          if (qt == queue.length) {
            // compact the queue
            int len = qt - qh;
            double[][] nq = new double[Math.max(1024, len * 2)][];
            System.arraycopy(queue, qh, nq, 0, len);
            queue = nq;
            qt = len;
            qh = 0;
          }
          queue[qt++] = h;
        }
      }
    }
    tileCount = n;
    tileMaps = Arrays.copyOf(maps, n * 8);
    cumWeight = new double[n];
    double sum = 0.0;
    for (int i = 0; i < n; i++) {
      sum += weights[i];
      cumWeight[i] = sum;
    }
    totalWeight = sum;
  }

  /**
   * area of the tile g(T) in the view: the integral over the central tile of |V'(g z)|^2 |g'(z)|^2, with
   * |g'(z)| = 1 / |C z + D|^2 for the normalised matrix (determinant 1)
   */
  private double tileWeight(double[] g) {
    double sum = 0.0;
    for (int k = 0; k < quadW.length; k++) {
      double x = quadX[k], y = quadY[k];
      double dr = g[4] * x - g[5] * y + g[6], di = g[4] * y + g[5] * x + g[7];
      double d2 = dr * dr + di * di;
      double[] w = apply(g, false, x, y);
      double v = viewDerivative2(view, w[0], w[1]);
      sum += quadW[k] * v / (d2 * d2);
    }
    return sum;
  }

  /** |V'(z)|^2 */
  static double viewDerivative2(int pView, double x, double y) {
    switch (pView) {
      case VIEW_HALF_PLANE: {
        double d = (1.0 - x) * (1.0 - x) + y * y;
        return 1.0 / (d * d);
      }
      case VIEW_BAND: {
        double re = 1.0 - (x * x - y * y), im = -2.0 * x * y;
        return 1.0 / (re * re + im * im);
      }
      default:
        return 1.0;
    }
  }

  /** the point of the view box (view coordinates) where the tiles are largest, or null if the box misses the model */
  private double[] startPoint(double vx0, double vx1, double vy0, double vy1) {
    double x = Math.max(vx0, Math.min(vx1, 0.0));
    switch (view) {
      case VIEW_HALF_PLANE:
        // tiles grow upwards on the screen, towards negative y
        return vy0 < 0.5 ? new double[] { x, vy0 } : null;
      case VIEW_BAND: {
        double y = Math.max(vy0, Math.min(vy1, 0.0));
        return Math.abs(y) < 0.25 * Math.PI ? new double[] { 0.5 * (vx0 + vx1), y } : null;
      }
      default: {
        double y = Math.max(vy0, Math.min(vy1, 0.0));
        return x * x + y * y < 1.0 ? new double[] { x, y } : null;
      }
    }
  }

  /**
   * The map g of the tile (unpanned) that contains the disk point (x, y): x is folded into the central tile by
   * stepping across the edges it lies beyond; null if it is too close to the rim
   */
  private double[] fold(double[][] steps, double x, double y) {
    double[] g = { 1, 0, 0, 0, 0, 0, 1, 0 };
    double wx = x, wy = y;
    double step = 2.0 * Math.PI / p;
    for (int it = 0; it < MAX_FOLD_STEPS; it++) {
      int kk = -1;
      for (int k = 0; k < p && kk < 0; k++) {
        double ex = edgeCentre * Math.cos(k * step) - wx, ey = edgeCentre * Math.sin(k * step) - wy;
        if (ex * ex + ey * ey < edgeRadius * edgeRadius) {
          kk = k;
        }
      }
      if (kk < 0) {
        return g;
      }
      // w <- (a^k b)^-1 (w), g <- g a^k b
      double[] inv = inverse(steps[kk]);
      double[] w = apply(inv, false, wx, wy);
      wx = w[0];
      wy = w[1];
      g = mul(g, steps[kk]);
      normalise(g);
    }
    return null;
  }

  /** the inverse of a Moebius matrix {A, B, C, D}: {D, -B, -C, A} */
  private static double[] inverse(double[] m) {
    return new double[] { m[6], m[7], -m[2], -m[3], -m[4], -m[5], m[0], m[1] };
  }

  /** bounding box {x0, x1, y0, y1} of the tile g(T) in view coordinates (points on its outline, padded) */
  private void viewBounds(double[] g, double[] pOut) {
    double[] u = new double[2];
    double x0 = Double.MAX_VALUE, x1 = -Double.MAX_VALUE, y0 = Double.MAX_VALUE, y1 = -Double.MAX_VALUE;
    for (int k = 0; k < outlineX.length; k++) {
      double[] v = apply(g, false, outlineX[k], outlineY[k]);
      toView(view, v[0], v[1], u);
      x0 = Math.min(x0, u[0]);
      x1 = Math.max(x1, u[0]);
      y0 = Math.min(y0, u[1]);
      y1 = Math.max(y1, u[1]);
    }
    // the edges between the outline points bulge out a little
    double pad = 0.05 * Math.max(x1 - x0, y1 - y0);
    pOut[0] = x0 - pad;
    pOut[1] = x1 + pad;
    pOut[2] = y0 - pad;
    pOut[3] = y1 + pad;
  }

  /** size of a tile with centre (x, y) in view coordinates relative to the central tile: |V'(z)| (1 - |z|^2) */
  static double viewScale(int pView, double x, double y) {
    double s = 1.0 - (x * x + y * y);
    switch (pView) {
      case VIEW_HALF_PLANE: {
        double d = (1.0 - x) * (1.0 - x) + y * y;
        return s / d;
      }
      case VIEW_BAND: {
        // |1 - z^2|
        double re = 1.0 - (x * x - y * y), im = -2.0 * x * y;
        return s / Math.hypot(re, im);
      }
      default:
        return s;
    }
  }

  /** disk point z -> view coordinates u */
  public static void toView(int pView, double x, double y, double[] pOut) {
    switch (pView) {
      case VIEW_HALF_PLANE: {
        // u = -i z / (1 - z)
        double d = (1.0 - x) * (1.0 - x) + y * y;
        pOut[0] = y / d;
        pOut[1] = -(x - x * x - y * y) / d;
        break;
      }
      case VIEW_BAND: {
        // u = artanh z = 1/2 log((1 + z) / (1 - z))
        double nr = 1.0 + x, ni = y, dr = 1.0 - x, di = -y;
        pOut[0] = 0.25 * Math.log((nr * nr + ni * ni) / (dr * dr + di * di));
        pOut[1] = 0.5 * (Math.atan2(ni, nr) - Math.atan2(di, dr));
        break;
      }
      default:
        pOut[0] = x;
        pOut[1] = y;
    }
  }

  /** view coordinates u -> disk point z; false if u is outside the model */
  public static boolean fromView(int pView, double u, double v, double[] pOut) {
    switch (pView) {
      case VIEW_HALF_PLANE: {
        if (!(v < 0.5)) {
          return false;
        }
        // z = w / (w + i), w = -u
        double wu = -u, wv = -v;
        double d = wu * wu + (wv + 1.0) * (wv + 1.0);
        pOut[0] = (wu * wu + wv * wv + wv) / d;
        pOut[1] = -wu / d;
        break;
      }
      case VIEW_BAND: {
        if (!(Math.abs(v) < 0.25 * Math.PI)) {
          return false;
        }
        // z = tanh(u + iv) = (sinh 2u + i sin 2v) / (cosh 2u + cos 2v)
        if (Math.abs(u) > 300.0) {
          pOut[0] = Math.signum(u);
          pOut[1] = 0.0;
          return false;
        }
        double d = Math.cosh(2.0 * u) + Math.cos(2.0 * v);
        pOut[0] = Math.sinh(2.0 * u) / d;
        pOut[1] = Math.sin(2.0 * v) / d;
        break;
      }
      default:
        pOut[0] = u;
        pOut[1] = v;
    }
    return pOut[0] * pOut[0] + pOut[1] * pOut[1] < 1.0;
  }

  /** a tile centre rounded to 1e-9: identifies a tile exactly (a single long hash would collide) */
  private static final class CentreKey {
    private final long a, b;

    CentreKey(long pA, long pB) {
      a = pA;
      b = pB;
    }

    @Override
    public boolean equals(Object o) {
      return o instanceof CentreKey && ((CentreKey) o).a == a && ((CentreKey) o).b == b;
    }

    @Override
    public int hashCode() {
      long h = a * 0x9E3779B97F4A7C15L + b * 0xC2B2AE3D27D4EB4FL;
      return (int) (h ^ (h >>> 32));
    }
  }

  private static CentreKey key(double x, double y) {
    return new CentreKey(Math.round(x * 1.0e9), Math.round(y * 1.0e9));
  }

  private static double acosh(double x) {
    return Math.log(x + Math.sqrt(x * x - 1.0));
  }

  /** z -> e^(i t) z */
  private static double[] rotation(double t) {
    double c = Math.cos(t / 2.0), s = Math.sin(t / 2.0);
    return new double[] { c, s, 0, 0, 0, 0, c, -s };
  }

  /** product of complex 2 x 2 matrices {Ar, Ai, Br, Bi, Cr, Ci, Dr, Di} */
  static double[] mul(double[] m, double[] n) {
    return new double[] {
        m[0] * n[0] - m[1] * n[1] + m[2] * n[4] - m[3] * n[5], m[0] * n[1] + m[1] * n[0] + m[2] * n[5] + m[3] * n[4],
        m[0] * n[2] - m[1] * n[3] + m[2] * n[6] - m[3] * n[7], m[0] * n[3] + m[1] * n[2] + m[2] * n[7] + m[3] * n[6],
        m[4] * n[0] - m[5] * n[1] + m[6] * n[4] - m[7] * n[5], m[4] * n[1] + m[5] * n[0] + m[6] * n[5] + m[7] * n[4],
        m[4] * n[2] - m[5] * n[3] + m[6] * n[6] - m[7] * n[7], m[4] * n[3] + m[5] * n[2] + m[6] * n[7] + m[7] * n[6] };
  }

  /** scale to determinant 1 (keeps the numbers bounded) */
  private static void normalise(double[] m) {
    double dr = m[0] * m[6] - m[1] * m[7] - (m[2] * m[4] - m[3] * m[5]);
    double di = m[0] * m[7] + m[1] * m[6] - (m[2] * m[5] + m[3] * m[4]);
    // 1 / sqrt(det)
    double mod = Math.sqrt(Math.hypot(dr, di)), arg = -0.5 * Math.atan2(di, dr);
    double sr = Math.cos(arg) / mod, si = Math.sin(arg) / mod;
    for (int k = 0; k < 8; k += 2) {
      double r = m[k] * sr - m[k + 1] * si, i = m[k] * si + m[k + 1] * sr;
      m[k] = r;
      m[k + 1] = i;
    }
  }

  /** f(z) = (A w + B) / (C w + D), w = flip ? conj(z) : z */
  static double[] apply(double[] m, boolean flip, double x, double y) {
    double wy = flip ? -y : y;
    double nr = m[0] * x - m[1] * wy + m[2], ni = m[0] * wy + m[1] * x + m[3];
    double dr = m[4] * x - m[5] * wy + m[6], di = m[4] * wy + m[5] * x + m[7];
    double den = dr * dr + di * di;
    return new double[] { (nr * dr + ni * di) / den, (ni * dr - nr * di) / den };
  }

  @Override
  public int getPlotsPerSample() {
    return plotsPerSample;
  }

  @Override
  public double getBrightnessFactor() {
    return Math.max(1.0, totalWeight / centralWeight) * stabMaps.length / (double) plotsPerSample;
  }

  public int getTileCount() {
    return tileCount;
  }

  @Override
  public boolean copy(double pX, double pY, double pU1, double pU2, double pU3, double[] pOut) {
    if (tileCount == 0) {
      return false;
    }
    double dx = pX - cx, dy = pY - cy;
    double ux = (cosr * dx + sinr * dy) / R, uy = (-sinr * dx + cosr * dy) / R;
    double zx, zy;
    if (view == VIEW_DISK) {
      zx = ux;
      zy = uy;
      if (zx * zx + zy * zy >= 1.0) {
        return false;
      }
    }
    else {
      double[] z = new double[2];
      if (!fromView(view, ux, uy, z)) {
        return false;
      }
      zx = z[0];
      zy = z[1];
    }
    // stabiliser element
    int s = (int) (pU2 * stabMaps.length);
    if (s >= stabMaps.length) {
      s = stabMaps.length - 1;
    }
    double[] h = stabMaps[s];
    double[] w = apply(h, stabFlip[s], zx, zy);
    // tile, by area
    double u = pU1 * totalWeight;
    int lo = 0, hi = tileCount - 1;
    while (lo < hi) {
      int mid = (lo + hi) >>> 1;
      if (cumWeight[mid] < u) {
        lo = mid + 1;
      }
      else {
        hi = mid;
      }
    }
    int o = lo * 8;
    double x = w[0], y = w[1];
    double nr = tileMaps[o] * x - tileMaps[o + 1] * y + tileMaps[o + 2], ni = tileMaps[o] * y + tileMaps[o + 1] * x + tileMaps[o + 3];
    double drr = tileMaps[o + 4] * x - tileMaps[o + 5] * y + tileMaps[o + 6], dii = tileMaps[o + 4] * y + tileMaps[o + 5] * x + tileMaps[o + 7];
    double den = drr * drr + dii * dii;
    double ox = (nr * drr + ni * dii) / den, oy = (ni * drr - nr * dii) / den;
    double lx, ly;
    if (view == VIEW_DISK) {
      lx = ox * R;
      ly = oy * R;
    }
    else {
      double[] v = new double[2];
      toView(view, ox, oy, v);
      lx = v[0] * R;
      ly = v[1] * R;
    }
    pOut[0] = cx + cosr * lx - sinr * ly;
    pOut[1] = cy + sinr * lx + cosr * ly;
    return true;
  }

  /** (pX, pY) in disk coordinates; a point outside the view model goes to (2, 0), outside the disk */
  public void toDisk(double pX, double pY, double[] pOut) {
    double dx = pX - cx, dy = pY - cy;
    double ux = (cosr * dx + sinr * dy) / R, uy = (-sinr * dx + cosr * dy) / R;
    if (!fromView(view, ux, uy, pOut)) {
      pOut[0] = 2.0;
      pOut[1] = 0.0;
    }
  }

  /** a disk point to world coordinates (through the view model) */
  public void fromDisk(double pX, double pY, double[] pOut) {
    double[] v = new double[2];
    toView(view, pX, pY, v);
    double lx = v[0] * R, ly = v[1] * R;
    pOut[0] = cx + cosr * lx - sinr * ly;
    pOut[1] = cy + sinr * lx + cosr * ly;
  }

  public int getP() {
    return p;
  }

  public int getQ() {
    return q;
  }

  public boolean hasMirrors() {
    return mirrors;
  }

  public double getRadius() {
    return R;
  }

  public int getView() {
    return view;
  }

  /** the pan a, {re, im} */
  public double[] getPan() {
    return new double[] { panRe, panIm };
  }

  /** Euclidean radius of the central tile's edge midpoints and vertices in the disk */
  public double getMidpointRadius() {
    return rM;
  }

  public double getVertexRadius() {
    return rV;
  }

  /** the central tile's edge k (normal at angle 2 pi k / p) as a circle: {centre x, centre y, radius} */
  public double[] getEdgeCircle(int k) {
    double a = 2.0 * Math.PI * k / p;
    return new double[] { edgeCentre * Math.cos(a), edgeCentre * Math.sin(a), edgeRadius };
  }

  /** tile i's map {Ar, Ai, Br, Bi, Cr, Ci, Dr, Di} (the pan included; for tests) */
  public double[] getTileMap(int i) {
    return Arrays.copyOfRange(tileMaps, i * 8, i * 8 + 8);
  }

  /** tile i's area in the view (view units: local frame / Distance), as used for choosing tiles */
  public double getTileArea(int i) {
    return i == 0 ? cumWeight[0] : cumWeight[i] - cumWeight[i - 1];
  }

  /** the area of the central tile in the view (where the motif is drawn) */
  public double getCentralArea() {
    return centralWeight;
  }

  public int getStabiliserSize() {
    return stabMaps.length;
  }

  public double[] getStabiliserMap(int s) {
    return stabMaps[s];
  }

  public boolean getStabiliserFlip(int s) {
    return stabFlip[s];
  }
}
