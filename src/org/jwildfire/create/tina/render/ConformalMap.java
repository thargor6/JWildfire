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

import org.jwildfire.create.tina.base.ConformalMapType;
import org.jwildfire.create.tina.base.Flame;
import org.jwildfire.create.tina.random.AbstractRandomGenerator;

/**
 * Conformal post-map (see ConformalMapType): moves every plotted point p to C + S e^(i rot) f(z), z = (p - C) / S.
 * The view in the map's output frame (the "view box", e^(-i rot) (q - C) / S over the view) bounds what is needed.
 *
 * <b>Droste</b>: in log coordinates zeta = log z + Zoom L the Droste picture repeats with L = ln Ratio (scale) and
 * 2 pi i (turn). The spiral is w = exp(beta zeta), beta = 2 pi i / (Twist L + 2 pi i): one turn of w walks Twist
 * scale steps (Twist 0 = the plain Droste effect, 1 = Escher's spiral, negative = the other way). A point's copies
 * are exp(beta (zeta + k L)) for all integers k; the levels that can reach the view (radii from half a pixel to
 * the farthest corner) are kmin..kmax. Copy k is copy 0 times exp(beta k L), so its area is Q^k times copy 0's,
 * Q = exp(2 Re(beta) L). Cut: only the annulus Inner radius <= |p - C| < Inner radius x Ratio is used, so the
 * copies fit together without overlapping (the source of a true Droste picture).
 *
 * <b>Log</b>: the copies log z + 2 pi i m in the bands of height 2 pi that reach the view.
 *
 * <b>Brightness.</b> A map stretches area by J = |f'(z)|^2, and a flame's density (its brightness) drops where it
 * is stretched. With Even brightness on, a copy is plotted with probability J / Jmax, Jmax = an exact bound of
 * J over the copies that can reach the view, so the picture has the source's density everywhere (divided by
 * Jmax, which the counts are weighted back by): like transforming a picture. Off, every copy is plotted (Droste:
 * copy k with probability Q^(k - kmax), even per copy but not within a copy) and the brightness follows the
 * stretch, the usual flame look; faster. Even brightness throws away the points that land where the map squeezes
 * the most: cheap for Droste (about Q / (Q - 1) points per iteration without a twist, roughly a tenth with one),
 * but for maps whose view spans many factors of scale (log, exp, inversion of a large region) almost every point
 * is thrown away, so it is meant mainly for Droste. The renderer (mapAll) plots all copies of a point that it keeps; the GPU
 * (one point per iteration, map) picks one copy (Droste: level k with probability proportional to Q^k, log: one
 * band) and keeps it with probability (J / Q^k) / max for Droste, J / Jmax for the others.
 */
public class ConformalMap {
  private final ConformalMapType type;
  private final boolean even;
  private final double cx, cy, s, cosr, sinr;
  /** view box in the output frame, its farthest corner */
  private final double bx0, bx1, by0, by1, dMax;
  /** Droste */
  private final double logRatio, br, bi, twistC, zoom, r0, r1, base;
  private final boolean cut;
  /** Droste levels kmin..kmin + nLevels - 1 (log Q, Q^n - 1); log bands mmin..mmin + nBands - 1 */
  private final int kmin, nLevels, mmin, nBands;
  private final double logQ, qn1;
  /** even brightness: log Jmax for mapAll; log of the GPU's acceptance bound (Droste: max of J / Q^k) */
  private final double logJMax, logAcceptMax;
  /** Moebius pole (input frame, units of S) */
  private final double pr, pi;
  private final double brightness, singleCopyWeight;

  /** the map of a flame, or null if it has none */
  public static ConformalMap create(Flame pFlame, int pImageWidth, int pImageHeight) {
    if (pFlame.getConformalType() == null || pFlame.getConformalType() == ConformalMapType.NONE) {
      return null;
    }
    return new ConformalMap(pFlame, pImageWidth, pImageHeight);
  }

  public static double clampRatio(double pRatio) {
    return pRatio < 1.01 ? 1.01 : (pRatio > 1.0e6 ? 1.0e6 : pRatio);
  }

  public ConformalMap(Flame pFlame, int pImageWidth, int pImageHeight) {
    type = pFlame.getConformalType();
    even = pFlame.isConformalEven();
    cx = pFlame.getConformalCentreX();
    cy = pFlame.getConformalCentreY();
    double sc = Math.abs(pFlame.getConformalScale());
    s = sc < 1.0e-9 ? 1.0e-9 : sc;
    double rot = Math.toRadians(pFlame.getConformalRotation());
    cosr = Math.cos(rot);
    sinr = Math.sin(rot);
    double[] box = RandomCopySymmetry.localViewBox(pFlame, pImageWidth, pImageHeight, cx, cy, pFlame.getConformalRotation());
    bx0 = box[0] / s;
    bx1 = box[1] / s;
    by0 = box[2] / s;
    by1 = box[3] / s;
    double ratio = clampRatio(pFlame.getConformalRatio());
    logRatio = Math.log(ratio);
    int twist = pFlame.getConformalTwist();
    double d = twist * twist * logRatio * logRatio + 4.0 * Math.PI * Math.PI;
    br = 4.0 * Math.PI * Math.PI / d;
    bi = 2.0 * Math.PI * twist * logRatio / d;
    // 1 / beta = 1 - i c
    twistC = twist * logRatio / (2.0 * Math.PI);
    zoom = pFlame.getConformalZoom();
    double ir = Math.abs(pFlame.getConformalInnerRadius());
    r0 = ir < 1.0e-9 ? 1.0e-9 : ir;
    r1 = r0 * ratio;
    base = Math.log(r0 / s) + zoom * logRatio;
    cut = pFlame.isConformalCut();
    pr = pFlame.getConformalPoleX() / s;
    pi = pFlame.getConformalPoleY() / s;
    // distances from the centre to the view box (output frame): nearest (0 inside, at least half a pixel) and farthest
    double nx = Math.max(bx0, Math.min(bx1, 0.0)), ny = Math.max(by0, Math.min(by1, 0.0));
    double dm = 0.0;
    for (int c = 0; c < 4; c++) {
      dm = Math.max(dm, Math.hypot((c & 1) == 0 ? bx0 : bx1, (c & 2) == 0 ? by0 : by1));
    }
    dMax = dm;
    double ppu = pFlame.getPixelsPerUnit() * pFlame.getCamZoom() * pFlame.getPixelsPerUnitScale();
    double halfPixel = 0.5 / (s * (ppu > 1.0e-12 ? ppu : 1.0e-12));
    double dMin = Math.max(Math.hypot(nx, ny), halfPixel);
    int km = 0, nl = 1, mm = 0, nb = 1;
    double lq = 1.0, q1 = 1.0, ljm = 0.0, lam = 0.0, bright = 1.0, single = 1.0;
    switch (type) {
      case DROSTE: {
        // level k reaches the view if its radius range meets [dMin, dMax]; region of level k: Re zeta in
        // [base + k L, base + (k + 1) L), Im zeta in (-pi, pi], |w| = exp(br Re - bi Im)
        double bl = br * logRatio, spread = Math.abs(bi) * Math.PI;
        int lo = (int) Math.ceil((Math.log(dMin) - br * base - spread) / bl) - 1;
        int hi = (int) Math.floor((Math.log(dMax) - br * base + spread) / bl);
        if (hi < lo) {
          hi = lo;
        }
        // at most 400 levels and Q^n below e^80 (the GPU computes in single precision); the levels dropped are
        // the innermost, far below a pixel
        int maxLevels = (int) Math.max(1.0, Math.min(400.0, Math.floor(80.0 / (2.0 * bl))));
        if (hi - lo + 1 > maxLevels) {
          lo = hi - maxLevels + 1;
        }
        km = lo;
        nl = hi - lo + 1;
        lq = 2.0 * bl;
        q1 = Math.expm1(lq * nl);
        double b2 = br * br + bi * bi;
        double sumQ = Math.exp(lq * km) * q1 / Math.expm1(lq);
        if (even) {
          // J = |beta|^2 |w|^2 / |z|^2 = |beta|^2 Q^k f e^(2 zoom L), f = exp(2 (br - 1) Re zeta - 2 bi Im zeta)
          ljm = Math.log(b2) + maxLogStretch(Math.log(dMax), km, nl);
          bright = Math.exp(ljm);
          double logFMax = 2.0 * (br - 1.0) * (br >= 1.0 ? base + logRatio : base) + 2.0 * Math.abs(bi) * Math.PI;
          lam = logFMax;
          single = b2 * Math.exp(logFMax + 2.0 * zoom * logRatio) * sumQ;
        }
        else {
          // copy k with probability Q^(k - kmax): density = annulus density x area(annulus) / area(copy kmax)
          double radial = (Math.exp(2.0 * br * (base + logRatio)) - Math.exp(2.0 * br * base)) / (2.0 * br);
          double angular = Math.abs(bi) < 1.0e-12 ? 2.0 * Math.PI : Math.sinh(2.0 * Math.PI * bi) / bi;
          double area0 = s * s * b2 * radial * angular, annulus = Math.PI * (r1 * r1 - r0 * r0);
          bright = area0 * Math.exp(lq * (km + nl - 1)) / annulus;
          single = area0 * sumQ / annulus;
        }
        break;
      }
      case LOG: {
        mm = (int) Math.floor((by0 + Math.PI) / (2.0 * Math.PI));
        nb = Math.max(1, (int) Math.floor((by1 + Math.PI) / (2.0 * Math.PI)) - mm + 1);
        // J = 1 / |z|^2 = exp(-2 Re w), Re w >= left edge in the view
        ljm = even ? -2.0 * Math.max(bx0, Math.log(halfPixel)) : 0.0;
        lam = ljm;
        bright = Math.exp(ljm);
        single = nb * Math.exp(ljm);
        break;
      }
      case EXP:
        // J = exp(2 Re z) = |w|^2 <= dMax^2
        ljm = even ? 2.0 * Math.log(dMax) : 0.0;
        break;
      case INVERSION:
        // J = 1 / |z|^4 = |w|^4 <= dMax^4
        ljm = even ? 4.0 * Math.log(dMax) : 0.0;
        break;
      case MOBIUS: {
        // J = |b|^4 / |b - z|^4 = |b + w|^4 / |b|^4 <= ((|b| + dMax) / |b|)^4
        double b = Math.hypot(pr, pi);
        ljm = even && b > 1.0e-9 ? 4.0 * Math.log((b + dMax) / b) : 0.0;
        break;
      }
      default:
        break;
    }
    if (type == ConformalMapType.EXP || type == ConformalMapType.INVERSION || type == ConformalMapType.MOBIUS) {
      lam = ljm;
      bright = Math.exp(ljm);
      single = bright;
    }
    kmin = km;
    nLevels = nl;
    mmin = mm;
    nBands = nb;
    logQ = lq;
    qn1 = q1;
    logJMax = ljm;
    logAcceptMax = lam;
    brightness = Math.max(1.0e-12, bright);
    singleCopyWeight = Math.max(1.0e-12, single);
  }

  /**
   * Droste: the largest log(|w|^2 / |z|^2) over the copies that can reach the view: for each level k, maximise
   * 2 (br (x + k L) - bi y) - 2 (x - zoom L) over the base rectangle x in [base, base + L], y in [-pi, pi]
   * subject to br (x + k L) - bi y <= log dMax (inside the view's circle). Linear in (x, y), so the maximum
   * lies at a vertex of the rectangle cut by that line.
   */
  private double maxLogStretch(double pLogDMax, int pKmin, int pLevels) {
    double best = -Double.MAX_VALUE;
    double x0 = base, x1 = base + logRatio, y0 = -Math.PI, y1 = Math.PI;
    for (int k = pKmin; k < pKmin + pLevels; k++) {
      double kl = k * logRatio;
      double[][] pts = new double[8][];
      int n = 0;
      pts[n++] = new double[] { x0, y0 };
      pts[n++] = new double[] { x0, y1 };
      pts[n++] = new double[] { x1, y0 };
      pts[n++] = new double[] { x1, y1 };
      if (Math.abs(bi) > 1.0e-15) {
        for (double x : new double[] { x0, x1 }) {
          double y = (br * (x + kl) - pLogDMax) / bi;
          if (y >= y0 && y <= y1) {
            pts[n++] = new double[] { x, y };
          }
        }
      }
      for (double y : new double[] { y0, y1 }) {
        double x = (pLogDMax + bi * y) / br - kl;
        if (x >= x0 && x <= x1) {
          pts[n++] = new double[] { x, y };
        }
      }
      for (int i = 0; i < n; i++) {
        double x = pts[i][0], y = pts[i][1];
        double lw = br * (x + kl) - bi * y;
        if (lw > pLogDMax + 1.0e-9) {
          continue;
        }
        best = Math.max(best, 2.0 * lw - 2.0 * (x - zoom * logRatio));
      }
    }
    return best == -Double.MAX_VALUE ? 0.0 : best;
  }

  /**
   * The region (world bounding box {xmin, xmax, ymin, ymax}) the map takes its points from, i.e. what it
   * brings into the view; the post symmetry must fill it (RandomCopySymmetry.localViewBox). Null without a map.
   * Droste: the disk of the outer radius (with Cut) or of the farthest view distance; LOG: the disk of radius
   * S exp(right edge); EXP: the strip of one period; MOBIUS and INVERSION: the inverse image of the view,
   * sampled on a grid. Limited to 20 times the view's size around the centre.
   */
  public static double[] sourceRegion(Flame pFlame, int pImageWidth, int pImageHeight) {
    if (pFlame.getConformalType() == null || pFlame.getConformalType() == ConformalMapType.NONE) {
      return null;
    }
    ConformalMap m = new ConformalMap(pFlame, pImageWidth, pImageHeight);
    double s = m.s, cx = m.cx, cy = m.cy;
    double size = Math.max(m.bx1 - m.bx0, m.by1 - m.by0) * s;
    double cap = 20.0 * size;
    switch (m.type) {
      case DROSTE: {
        double r = m.cut ? m.r1 : Math.min(cap, Math.max(m.r1, m.dMax * s));
        return new double[] { cx - r, cx + r, cy - r, cy + r };
      }
      case LOG: {
        double r = Math.min(cap, s * Math.exp(Math.min(50.0, m.bx1)));
        return new double[] { cx - r, cx + r, cy - r, cy + r };
      }
      case EXP: {
        double ppu = pFlame.getPixelsPerUnit() * pFlame.getCamZoom() * pFlame.getPixelsPerUnitScale();
        double x0 = Math.max(-cap, s * Math.log(Math.max(1.0e-300, 0.5 / (s * Math.max(1.0e-12, ppu)))));
        double x1 = Math.min(cap, s * Math.log(Math.max(1.0e-300, m.dMax)));
        return new double[] { cx + Math.min(x0, x1), cx + Math.max(x0, x1), cy - Math.PI * s, cy + Math.PI * s };
      }
      default: {
        // inverse images of a grid over the view (output frame): Moebius z = b w / (b + w), inversion z = 1 / conj(w)
        double x0 = Double.MAX_VALUE, x1 = -Double.MAX_VALUE, y0 = Double.MAX_VALUE, y1 = -Double.MAX_VALUE;
        int n = 48;
        for (int i = 0; i <= n; i++) {
          for (int j = 0; j <= n; j++) {
            // a grid point w of the view in the output frame (the rotation acts after the map)
            double ox = m.bx0 + (m.bx1 - m.bx0) * i / n, oy = m.by0 + (m.by1 - m.by0) * j / n;
            double wx = ox, wy = oy;
            double zx, zy;
            if (m.type == ConformalMapType.MOBIUS && m.pr * m.pr + m.pi * m.pi >= 1.0e-18) {
              double nr = m.pr * wx - m.pi * wy, ni = m.pr * wy + m.pi * wx, dr = m.pr + wx, di = m.pi + wy, dd = dr * dr + di * di;
              if (dd < 1.0e-300) {
                continue;
              }
              zx = (nr * dr + ni * di) / dd;
              zy = (ni * dr - nr * di) / dd;
            }
            else if (m.type == ConformalMapType.INVERSION) {
              double r2 = wx * wx + wy * wy;
              if (r2 < 1.0e-300) {
                continue;
              }
              zx = wx / r2;
              zy = wy / r2;
            }
            else {
              zx = wx;
              zy = wy;
            }
            x0 = Math.min(x0, zx * s);
            x1 = Math.max(x1, zx * s);
            y0 = Math.min(y0, zy * s);
            y1 = Math.max(y1, zy * s);
          }
        }
        if (x0 > x1) {
          return null;
        }
        return new double[] { cx + Math.max(-cap, x0), cx + Math.min(cap, x1), cy + Math.max(-cap, y0), cy + Math.min(cap, y1) };
      }
    }
  }

  /** counts are weighted by this (with mapAll) so the picture keeps the source's brightness */
  public double getBrightnessFactor() {
    return brightness;
  }

  /** the weight for one copy per point (map, as on the GPU) */
  public double getSingleCopyWeight() {
    return singleCopyWeight;
  }

  private void out(double wx, double wy, double[] pOut, int pIndex) {
    pOut[2 * pIndex] = cx + s * (cosr * wx - sinr * wy);
    pOut[2 * pIndex + 1] = cy + s * (sinr * wx + cosr * wy);
  }

  /** keep with probability exp(pLogP) (always if pLogP >= 0) */
  private static boolean accept(double pLogP, double pU) {
    return pLogP >= 0.0 || pU < Math.exp(pLogP);
  }

  /**
   * All the copies of (pX, pY) the renderer plots, into pOut (pairs x, y; room for maxCopies() pairs); returns
   * their number.
   */
  public int mapAll(double pX, double pY, AbstractRandomGenerator pRandom, double[] pOut) {
    double dx = pX - cx, dy = pY - cy;
    double zx = dx / s, zy = dy / s;
    double z2 = zx * zx + zy * zy;
    switch (type) {
      case DROSTE: {
        double r = Math.sqrt(dx * dx + dy * dy);
        if (r < 1.0e-300 || (cut && (r < r0 || r >= r1))) {
          return 0;
        }
        double zr0 = Math.log(r / s) + zoom * logRatio, zi = Math.atan2(dy, dx);
        double logZ2 = Math.log(z2), logDMax = Math.log(dMax), lb2 = Math.log(br * br + bi * bi);
        int n = 0;
        for (int j = nLevels - 1; j >= 0; j--) {
          double zr = zr0 + (kmin + j) * logRatio;
          double ar = br * zr - bi * zi, ai = br * zi + bi * zr;
          // outside the view's circle: cannot be seen
          if (ar > logDMax) {
            continue;
          }
          double lp = even ? lb2 + 2.0 * ar - logZ2 - logJMax : logQ * (j - (nLevels - 1));
          if (!accept(lp, pRandom.random())) {
            continue;
          }
          double e = Math.exp(ar);
          out(e * Math.cos(ai), e * Math.sin(ai), pOut, n++);
        }
        return n;
      }
      case LOG: {
        if (z2 < 1.0e-300 || (even && !accept(-Math.log(z2) - logJMax, pRandom.random()))) {
          return 0;
        }
        double wx = 0.5 * Math.log(z2), a = Math.atan2(zy, zx);
        for (int m = 0; m < nBands; m++) {
          out(wx, a + 2.0 * Math.PI * (mmin + m), pOut, m);
        }
        return nBands;
      }
      default: {
        double[] o = new double[2];
        if (!single(zx, zy, o) || (even && !accept(logJ(zx, zy) - logJMax, pRandom.random()))) {
          return 0;
        }
        out(o[0], o[1], pOut, 0);
        return 1;
      }
    }
  }

  /** log J for the single-valued maps */
  private double logJ(double zx, double zy) {
    switch (type) {
      case EXP:
        return 2.0 * zx;
      case INVERSION:
        return -2.0 * Math.log(zx * zx + zy * zy);
      case MOBIUS: {
        double b2 = pr * pr + pi * pi;
        if (b2 < 1.0e-18) {
          return 0.0;
        }
        double dr = pr - zx, di = pi - zy;
        return 2.0 * Math.log(b2) - 2.0 * Math.log(dr * dr + di * di);
      }
      default:
        return 0.0;
    }
  }

  /** the single-valued maps in the output frame (before rotation and scale); false at a pole or out of range */
  private boolean single(double zx, double zy, double[] w) {
    switch (type) {
      case EXP: {
        if (zx > 700.0) {
          return false;
        }
        double e = Math.exp(zx);
        w[0] = e * Math.cos(zy);
        w[1] = e * Math.sin(zy);
        return true;
      }
      case MOBIUS: {
        // w = b z / (b - z)
        if (pr * pr + pi * pi < 1.0e-18) {
          w[0] = zx;
          w[1] = zy;
          return true;
        }
        double nr = pr * zx - pi * zy, ni = pr * zy + pi * zx;
        double dr = pr - zx, di = pi - zy;
        double dd = dr * dr + di * di;
        if (dd < 1.0e-300) {
          return false;
        }
        w[0] = (nr * dr + ni * di) / dd;
        w[1] = (ni * dr - nr * di) / dd;
        return true;
      }
      case INVERSION: {
        double r2 = zx * zx + zy * zy;
        if (r2 < 1.0e-300) {
          return false;
        }
        w[0] = zx / r2;
        w[1] = zy / r2;
        return true;
      }
      default:
        w[0] = zx;
        w[1] = zy;
        return true;
    }
  }

  /** room needed by mapAll (in copies) */
  public int maxCopies() {
    return Math.max(nLevels, nBands);
  }

  /**
   * One copy of (pX, pY) into pOut (the GPU's way: pU1 picks the Droste level, pU2 the log band, pU3 decides the
   * even-brightness acceptance). False if the point is not plotted. ConformalMapWFFunc mirrors it.
   */
  public boolean map(double pX, double pY, double pU1, double pU2, double pU3, double[] pOut) {
    double dx = pX - cx, dy = pY - cy;
    double zx = dx / s, zy = dy / s;
    double wx, wy;
    switch (type) {
      case DROSTE: {
        double r = Math.sqrt(dx * dx + dy * dy);
        if (r < 1.0e-300 || (cut && (r < r0 || r >= r1))) {
          return false;
        }
        double zr = Math.log(r / s) + zoom * logRatio, zi = Math.atan2(dy, dx);
        // even brightness: keep with probability f / fmax, f = J / Q^k up to a constant
        if (even && !accept(2.0 * (br - 1.0) * zr - 2.0 * bi * zi - logAcceptMax, pU3)) {
          return false;
        }
        // level k = kmin + j with probability proportional to Q^j (the copy's area)
        double j = Math.floor(Math.log1p(pU1 * qn1) / logQ);
        if (j > nLevels - 1) {
          j = nLevels - 1;
        }
        zr += (kmin + j) * logRatio;
        double ar = br * zr - bi * zi, ai = br * zi + bi * zr;
        if (ar > 700.0) {
          return false;
        }
        double e = Math.exp(ar);
        wx = e * Math.cos(ai);
        wy = e * Math.sin(ai);
        break;
      }
      case LOG: {
        double r2 = zx * zx + zy * zy;
        if (r2 < 1.0e-300 || (even && !accept(-Math.log(r2) - logAcceptMax, pU3))) {
          return false;
        }
        double m = mmin + Math.floor(pU2 * nBands);
        if (m > mmin + nBands - 1) {
          m = mmin + nBands - 1;
        }
        wx = 0.5 * Math.log(r2);
        wy = Math.atan2(zy, zx) + 2.0 * Math.PI * m;
        break;
      }
      default: {
        double[] o = new double[2];
        if (!single(zx, zy, o) || (even && !accept(logJ(zx, zy) - logAcceptMax, pU3))) {
          return false;
        }
        wx = o[0];
        wy = o[1];
      }
    }
    pOut[0] = cx + s * (cosr * wx - sinr * wy);
    pOut[1] = cy + s * (sinr * wx + cosr * wy);
    return !(Double.isNaN(pOut[0]) || Double.isNaN(pOut[1]) || Double.isInfinite(pOut[0]) || Double.isInfinite(pOut[1]));
  }

  public ConformalMapType getType() {
    return type;
  }

  public boolean isEven() {
    return even;
  }

  /** Droste: beta = {re, im}, ln Ratio, the base of the copy levels, twist L / (2 pi) (for tests) */
  public double[] getDrosteParameters() {
    return new double[] { br, bi, logRatio, base, twistC };
  }

  /** {kmin, Droste levels, log Q, Q^n - 1, mmin, log bands, log of the single-copy acceptance bound, log Jmax} */
  public double[] getLevels() {
    return new double[] { kmin, nLevels, logQ, qn1, mmin, nBands, logAcceptMax, logJMax };
  }

  /** the view box in the output frame (units of Scale) */
  public double[] getViewBox() {
    return new double[] { bx0, bx1, by0, by1 };
  }
}
