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

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;
import java.io.File;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.jwildfire.create.tina.base.ContourLineColor;
import org.jwildfire.create.tina.base.ContourMode;
import org.jwildfire.create.tina.base.Flame;
import org.jwildfire.create.tina.base.raster.AbstractRaster;
import org.jwildfire.create.tina.palette.RGBColor;
import org.jwildfire.create.tina.palette.RGBPalette;
import org.jwildfire.image.SimpleImage;

/**
 * Contour rendering: lines of equal density (iso-lines of DensityHeightMap) traced by marching squares, joined
 * into polylines, simplified (Ramer-Douglas-Peucker, 0.3 px; lines under 3 px are dropped) and drawn over the
 * image, or written as SVG for pen plotters (one Inkscape layer per level).
 *
 * Levels: Levels lines evenly spaced between Threshold and the top of the height range,
 * level k at threshold + (1 - threshold) * (k + 0.5) / levels.
 */
public class ContourRenderer {
  /** lines shorter than this (pixels) are left out: specks from render noise, useless to a pen plotter */
  public static final double MIN_LENGTH = 3.0;

  /** one traced line: points (x0, y0, x1, y1, ...) in output pixels, the level index and whether it is closed */
  public static class ContourLine {
    public final int level;
    public final double[] pts;
    public final boolean closed;

    ContourLine(int pLevel, double[] pPts, boolean pClosed) {
      level = pLevel;
      pts = pPts;
      closed = pClosed;
    }
  }

  public static boolean isActive(Flame pFlame) {
    return pFlame != null && pFlame.getContourMode() != null && pFlame.getContourMode() != ContourMode.OFF
        && !pFlame.getSolidRenderSettings().isSolidRenderingEnabled();
  }

  public static int clampLevels(int pLevels) {
    return pLevels < 1 ? 1 : (pLevels > 200 ? 200 : pLevels);
  }

  /** the contours of the flame's density, in pixels of a pWidth x pHeight image */
  public static List<ContourLine> trace(Flame pFlame, AbstractRaster pRaster, int pBorderWidth, int pOversample, int pWidth, int pHeight) {
    DensityHeightMap map = DensityHeightMap.compute(pRaster, pBorderWidth, pOversample, pWidth, pHeight, pFlame.getContourSoftness());
    if (map == null) {
      return new ArrayList<ContourLine>();
    }
    return trace(map, clampLevels(pFlame.getContourLevels()), pFlame.getContourThreshold());
  }

  public static List<ContourLine> trace(DensityHeightMap pMap, int pLevels, double pThreshold) {
    double thr = pThreshold < 0.0 ? 0.0 : (pThreshold > 0.99 ? 0.99 : pThreshold);
    List<ContourLine> res = new ArrayList<ContourLine>();
    for (int k = 0; k < pLevels; k++) {
      double iso = thr + (1.0 - thr) * (k + 0.5) / pLevels;
      traceLevel(pMap, iso, k, res);
    }
    return res;
  }

  /** marching squares on the pixel centres for one iso value, segments joined through shared cell edges */
  private static void traceLevel(DensityHeightMap m, double iso, int level, List<ContourLine> res) {
    int w = m.width, h = m.height;
    double[] v = m.h;
    // segments: endpoints given as edge ids; edge id = 2 * (y * w + x) (+1 for the vertical edge below (x, y))
    List<long[]> segs = new ArrayList<long[]>();
    Map<Long, double[]> edgePoint = new HashMap<Long, double[]>();
    for (int y = 0; y < h - 1; y++) {
      for (int x = 0; x < w - 1; x++) {
        double a = v[y * w + x], b = v[y * w + x + 1], c = v[(y + 1) * w + x + 1], d = v[(y + 1) * w + x];
        int idx = (a >= iso ? 8 : 0) | (b >= iso ? 4 : 0) | (c >= iso ? 2 : 0) | (d >= iso ? 1 : 0);
        if (idx == 0 || idx == 15) {
          continue;
        }
        long top = 2L * (y * (long) w + x), bottom = 2L * ((y + 1) * (long) w + x), left = 2L * (y * (long) w + x) + 1, right = 2L * (y * (long) w + x + 1) + 1;
        switch (idx) {
          case 1:
          case 14:
            addSeg(segs, left, bottom);
            break;
          case 2:
          case 13:
            addSeg(segs, bottom, right);
            break;
          case 3:
          case 12:
            addSeg(segs, left, right);
            break;
          case 4:
          case 11:
            addSeg(segs, top, right);
            break;
          case 6:
          case 9:
            addSeg(segs, top, bottom);
            break;
          case 7:
          case 8:
            addSeg(segs, left, top);
            break;
          case 5:
          case 10: {
            // saddle: decided by the cell centre
            boolean centreHigh = (a + b + c + d) * 0.25 >= iso;
            boolean aHigh = (idx == 10);
            if (aHigh == centreHigh) {
              // high corners a, c joined through the centre
              addSeg(segs, left, bottom);
              addSeg(segs, top, right);
            }
            else {
              addSeg(segs, left, top);
              addSeg(segs, bottom, right);
            }
            break;
          }
          default:
            break;
        }
        putPoint(edgePoint, top, x, y, a, x + 1, y, b, iso);
        putPoint(edgePoint, bottom, x, y + 1, d, x + 1, y + 1, c, iso);
        putPoint(edgePoint, left, x, y, a, x, y + 1, d, iso);
        putPoint(edgePoint, right, x + 1, y, b, x + 1, y + 1, c, iso);
      }
    }
    // join segments into polylines
    Map<Long, List<Integer>> byEdge = new HashMap<Long, List<Integer>>();
    for (int i = 0; i < segs.size(); i++) {
      long[] s = segs.get(i);
      addIndex(byEdge, s[0], i);
      addIndex(byEdge, s[1], i);
    }
    boolean[] used = new boolean[segs.size()];
    for (int i = 0; i < segs.size(); i++) {
      if (used[i]) {
        continue;
      }
      used[i] = true;
      List<Long> chain = new ArrayList<Long>();
      chain.add(segs.get(i)[0]);
      chain.add(segs.get(i)[1]);
      // forward from the end, then backward from the start
      extend(chain, byEdge, segs, used, true);
      extend(chain, byEdge, segs, used, false);
      boolean closed = chain.size() > 3 && chain.get(0).longValue() == chain.get(chain.size() - 1).longValue();
      double[] pts = new double[chain.size() * 2];
      for (int j = 0; j < chain.size(); j++) {
        double[] p = edgePoint.get(chain.get(j));
        pts[2 * j] = p[0];
        pts[2 * j + 1] = p[1];
      }
      double[] simple = simplify(pts, 0.3);
      if (simple.length >= 4 && length(simple) >= MIN_LENGTH) {
        res.add(new ContourLine(level, simple, closed));
      }
    }
  }

  private static double length(double[] pts) {
    double l = 0.0;
    for (int i = 2; i < pts.length; i += 2) {
      l += Math.hypot(pts[i] - pts[i - 2], pts[i + 1] - pts[i - 1]);
    }
    return l;
  }

  private static void extend(List<Long> chain, Map<Long, List<Integer>> byEdge, List<long[]> segs, boolean[] used, boolean atEnd) {
    while (true) {
      long e = atEnd ? chain.get(chain.size() - 1) : chain.get(0);
      List<Integer> cand = byEdge.get(e);
      int next = -1;
      if (cand != null) {
        for (Integer c : cand) {
          if (!used[c]) {
            next = c;
            break;
          }
        }
      }
      if (next < 0) {
        return;
      }
      used[next] = true;
      long[] s = segs.get(next);
      long other = (s[0] == e) ? s[1] : s[0];
      if (atEnd) {
        chain.add(other);
      }
      else {
        chain.add(0, other);
      }
    }
  }

  private static void addSeg(List<long[]> segs, long e0, long e1) {
    segs.add(new long[] { e0, e1 });
  }

  private static void addIndex(Map<Long, List<Integer>> m, long e, int i) {
    List<Integer> l = m.get(e);
    if (l == null) {
      l = new ArrayList<Integer>(2);
      m.put(e, l);
    }
    l.add(i);
  }

  /** the iso point on the edge between two pixel centres (pixel centre = x + 0.5) */
  private static void putPoint(Map<Long, double[]> m, long id, int x0, int y0, double v0, int x1, int y1, double v1, double iso) {
    if (m.containsKey(id)) {
      return;
    }
    if ((v0 >= iso) == (v1 >= iso)) {
      return;
    }
    double t = (iso - v0) / (v1 - v0);
    m.put(id, new double[] { x0 + 0.5 + t * (x1 - x0), y0 + 0.5 + t * (y1 - y0) });
  }

  /** Ramer-Douglas-Peucker on a flat point list */
  static double[] simplify(double[] pts, double tol) {
    int n = pts.length / 2;
    if (n <= 2) {
      return pts;
    }
    boolean[] keep = new boolean[n];
    keep[0] = keep[n - 1] = true;
    int[] stack = new int[2 * n];
    int sp = 0;
    stack[sp++] = 0;
    stack[sp++] = n - 1;
    double tol2 = tol * tol;
    while (sp > 0) {
      int b = stack[--sp], a = stack[--sp];
      double ax = pts[2 * a], ay = pts[2 * a + 1], bx = pts[2 * b], by = pts[2 * b + 1];
      double dx = bx - ax, dy = by - ay, len2 = dx * dx + dy * dy;
      double best = -1.0;
      int bi = -1;
      for (int i = a + 1; i < b; i++) {
        double px = pts[2 * i] - ax, py = pts[2 * i + 1] - ay, d2;
        if (len2 < 1e-12) {
          d2 = px * px + py * py;
        }
        else {
          double cr = px * dy - py * dx;
          d2 = cr * cr / len2;
        }
        if (d2 > best) {
          best = d2;
          bi = i;
        }
      }
      if (bi >= 0 && best > tol2) {
        keep[bi] = true;
        stack[sp++] = a;
        stack[sp++] = bi;
        stack[sp++] = bi;
        stack[sp++] = b;
      }
    }
    int c = 0;
    for (int i = 0; i < n; i++) {
      if (keep[i]) {
        c++;
      }
    }
    double[] out = new double[2 * c];
    int j = 0;
    for (int i = 0; i < n; i++) {
      if (keep[i]) {
        out[j++] = pts[2 * i];
        out[j++] = pts[2 * i + 1];
      }
    }
    return out;
  }

  /** colour of a level as 0xRRGGBB */
  public static int levelColor(Flame pFlame, int pLevel, int pLevels) {
    ContourLineColor lc = pFlame.getContourLineColor() != null ? pFlame.getContourLineColor() : ContourLineColor.GRADIENT;
    switch (lc) {
      case BLACK:
        return 0x000000;
      case WHITE:
        return 0xffffff;
      case GRADIENT:
      default: {
        RGBPalette pal = pFlame.getFirstLayer().getPalette();
        int idx = (int) ((pLevel + 0.5) / pLevels * (RGBPalette.PALETTE_SIZE - 1) + 0.5);
        RGBColor c = pal.getColor(Math.max(0, Math.min(RGBPalette.PALETTE_SIZE - 1, idx)));
        return (c.getRed() << 16) | (c.getGreen() << 8) | c.getBlue();
      }
    }
  }

  /**
   * Draws the contours into the top left pWidth x pHeight pixels of pImage (pRenderScale > 1: the image is that
   * many times larger than the raster's image). LINES mode first clears the area (white for Paper, else black).
   */
  public static void apply(Flame pFlame, AbstractRaster pRaster, int pBorderWidth, int pOversample, SimpleImage pImage, int pRenderScale, int pWidth, int pHeight) {
    if (!isActive(pFlame) || pRaster == null || pImage == null) {
      return;
    }
    int scale = pRenderScale < 1 ? 1 : pRenderScale;
    int w = Math.min(pWidth, pImage.getImageWidth()), h = Math.min(pHeight, pImage.getImageHeight());
    List<ContourLine> lines = trace(pFlame, pRaster, pBorderWidth, pOversample, w / scale, h / scale);
    Graphics2D g = pImage.getBufferedImg().createGraphics();
    try {
      g.setClip(0, 0, w, h);
      if (pFlame.getContourMode() == ContourMode.LINES) {
        g.setColor(pFlame.isContourPaper() ? Color.WHITE : Color.BLACK);
        g.fillRect(0, 0, w, h);
      }
      g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
      g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
      float lw = (float) Math.max(0.1, pFlame.getContourLineWidth() * scale);
      g.setStroke(new BasicStroke(lw, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
      int levels = clampLevels(pFlame.getContourLevels());
      for (ContourLine l : lines) {
        g.setColor(new Color(levelColor(pFlame, l.level, levels)));
        Path2D.Double p = new Path2D.Double();
        p.moveTo(l.pts[0] * scale, l.pts[1] * scale);
        for (int i = 2; i < l.pts.length; i += 2) {
          p.lineTo(l.pts[i] * scale, l.pts[i + 1] * scale);
        }
        if (l.closed) {
          p.closePath();
        }
        g.draw(p);
      }
    }
    finally {
      g.dispose();
    }
  }

  /** writes the contours as SVG: one Inkscape layer (group) per level, plotter friendly (no fills, no background), 1 unit = 1 pixel */
  public static void writeSVG(Flame pFlame, List<ContourLine> pLines, int pWidth, int pHeight, File pFile) throws IOException {
    int levels = clampLevels(pFlame.getContourLevels());
    try (Writer out = new OutputStreamWriter(Files.newOutputStream(pFile.toPath()), StandardCharsets.UTF_8)) {
      out.write("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
      out.write(String.format(Locale.US, "<svg xmlns=\"http://www.w3.org/2000/svg\" xmlns:inkscape=\"http://www.inkscape.org/namespaces/inkscape\" width=\"%d\" height=\"%d\" viewBox=\"0 0 %d %d\">\n", pWidth, pHeight, pWidth, pHeight));
      out.write("  <!-- contours of the flame density, made by JWildfire; one layer per level -->\n");
      double lw = Math.max(0.1, pFlame.getContourLineWidth());
      for (int k = 0; k < levels; k++) {
        StringBuilder sb = new StringBuilder();
        for (ContourLine l : pLines) {
          if (l.level != k) {
            continue;
          }
          sb.append("    <path d=\"M");
          for (int i = 0; i < l.pts.length; i += 2) {
            if (i > 0) {
              sb.append(" L");
            }
            sb.append(String.format(Locale.US, "%.2f %.2f", l.pts[i], l.pts[i + 1]));
          }
          if (l.closed) {
            sb.append(" Z");
          }
          sb.append("\"/>\n");
        }
        if (sb.length() == 0) {
          continue;
        }
        out.write(String.format(Locale.US, "  <g inkscape:groupmode=\"layer\" inkscape:label=\"level %d\" fill=\"none\" stroke=\"#%06x\" stroke-width=\"%.2f\" stroke-linecap=\"round\" stroke-linejoin=\"round\">\n",
            k + 1, levelColor(pFlame, k, levels), lw));
        out.write(sb.toString());
        out.write("  </g>\n");
      }
      out.write("</svg>\n");
    }
  }
}
