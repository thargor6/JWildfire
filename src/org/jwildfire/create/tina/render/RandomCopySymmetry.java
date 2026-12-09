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

import org.jwildfire.create.tina.base.Flame;
import org.jwildfire.create.tina.base.PostSymmetryType;

/**
 * Post symmetries that spread copies of the flame over the whole view: wallpaper groups, frieze groups,
 * quasiperiodic and hyperbolic tilings. Each plotted point goes to one copy chosen at random, so the cost per point does
 * not depend on the number of copies; LogScaleCalculator multiplies the counts by getBrightnessFactor() so
 * each copy looks as bright as the flame alone.
 */
public interface RandomCopySymmetry {

  /** points plotted per iteration */
  int getPlotsPerSample();

  /** copies a sample is spread over, divided by the plots per sample */
  double getBrightnessFactor();

  /**
   * Writes one random copy of (pX, pY) to pOut; pU1..pU3 are uniform random numbers in [0, 1). Returns false
   * when that copy is cut away (it is not plotted).
   */
  boolean copy(double pX, double pY, double pU1, double pU2, double pU3, double[] pOut);

  /** the random-copy symmetry of a flame, or null for the other types */
  static RandomCopySymmetry create(Flame pFlame, int pImageWidth, int pImageHeight) {
    PostSymmetryType type = pFlame.getPostSymmetryType();
    if (type == null) {
      return null;
    }
    if (type.isWallpaperGroup()) {
      return new WallpaperSymmetry(pFlame, pImageWidth, pImageHeight);
    }
    if (type.isFriezeGroup()) {
      return new FriezeSymmetry(pFlame, pImageWidth, pImageHeight);
    }
    if (type.isQuasiperiodic()) {
      return QuasiSymmetry.get(pFlame, pImageWidth, pImageHeight);
    }
    if (type.isHyperbolic()) {
      return HyperbolicSymmetry.get(pFlame, pImageWidth, pImageHeight);
    }
    if (type.isSpaceGroup()) {
      return new SpaceGroupSymmetry(pFlame, pImageWidth, pImageHeight);
    }
    if (type.isPolyhedral()) {
      return new PolyhedralSymmetry(pFlame);
    }
    return null;
  }

  /** the number of points plotted per iteration: the post symmetry order, 1..64 */
  static int plotsPerSample(Flame pFlame) {
    int m = pFlame.getPostSymmetryOrder();
    return m < 1 ? 1 : (m > 64 ? 64 : m);
  }

  /**
   * The view as a box {xmin, xmax, ymin, ymax} in the symmetry's local frame (origin at the post symmetry
   * centre, turned by the post symmetry rotation): the bounding box of the view's corners for both roll
   * directions, with a small margin; with a 3D camera the visible part of the plane is not a rectangle, so
   * a generous square is used.
   */
  static double[] localViewBox(Flame pFlame, int pImageWidth, int pImageHeight) {
    double[] box = localViewBox(pFlame, pImageWidth, pImageHeight, pFlame.getPostSymmetryCentreX(), pFlame.getPostSymmetryCentreY(), pFlame.getPostSymmetryRotation());
    // a conformal post-map takes its points from a different region (e.g. the Droste annulus, or everything
    // that the map brings into the view): the symmetry must fill that region too
    double[] src = ConformalMap.sourceRegion(pFlame, pImageWidth, pImageHeight);
    if (src != null) {
      double r = Math.toRadians(pFlame.getPostSymmetryRotation());
      double cosr = Math.cos(r), sinr = Math.sin(r);
      for (int c = 0; c < 4; c++) {
        double dx = ((c & 1) == 0 ? src[0] : src[1]) - pFlame.getPostSymmetryCentreX(), dy = ((c & 2) == 0 ? src[2] : src[3]) - pFlame.getPostSymmetryCentreY();
        double ux = cosr * dx + sinr * dy, uy = -sinr * dx + cosr * dy;
        box[0] = Math.min(box[0], ux);
        box[1] = Math.max(box[1], ux);
        box[2] = Math.min(box[2], uy);
        box[3] = Math.max(box[3], uy);
      }
    }
    return box;
  }

  /** the view box in the frame centred on (pCentreX, pCentreY) and turned by pRotationDeg */
  static double[] localViewBox(Flame pFlame, int pImageWidth, int pImageHeight, double pCentreX, double pCentreY, double pRotationDeg) {
    double cx = pCentreX, cy = pCentreY;
    double r = Math.toRadians(pRotationDeg);
    double cosr = Math.cos(r), sinr = Math.sin(r);
    double ppu = pFlame.getPixelsPerUnit() * pFlame.getCamZoom() * pFlame.getPixelsPerUnitScale();
    if (!(ppu > 1.0e-12)) {
      ppu = 1.0e-12;
    }
    double hw = 0.5 * pImageWidth / ppu * 1.02 + 4.0 / ppu, hh = 0.5 * pImageHeight / ppu * 1.02 + 4.0 / ppu;
    boolean flat = Math.abs(pFlame.getCamPitch()) < 1.0e-9 && Math.abs(pFlame.getCamYaw()) < 1.0e-9 && Math.abs(pFlame.getCamPerspective()) < 1.0e-9;
    if (!flat) {
      hw = hh = 2.0 * Math.hypot(hw, hh);
    }
    double roll = Math.toRadians(pFlame.getCamRoll());
    double xmin = Double.MAX_VALUE, xmax = -Double.MAX_VALUE, ymin = Double.MAX_VALUE, ymax = -Double.MAX_VALUE;
    for (int c = 0; c < 8; c++) {
      double rr = (c < 4) ? roll : -roll;
      double ex = ((c & 1) == 0) ? -hw : hw, ey = ((c & 2) == 0) ? -hh : hh;
      double wx = pFlame.getCentreX() + Math.cos(rr) * ex - Math.sin(rr) * ey;
      double wy = pFlame.getCentreY() + Math.sin(rr) * ex + Math.cos(rr) * ey;
      double dx = wx - cx, dy = wy - cy;
      double ux = cosr * dx + sinr * dy, uy = -sinr * dx + cosr * dy;
      xmin = Math.min(xmin, ux);
      xmax = Math.max(xmax, ux);
      ymin = Math.min(ymin, uy);
      ymax = Math.max(ymax, uy);
    }
    return new double[] { xmin, xmax, ymin, ymax };
  }
}
