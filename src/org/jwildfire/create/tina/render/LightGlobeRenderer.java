/*
  JWildfire - an image and animation processor written in Java 
  Copyright (C) 1995-2016 Andreas Maschke

  Light globes: Brad Stefanov (snicker02), 2026, with Campfire (snicker02.github.io).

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

import java.util.List;

import org.jwildfire.base.Prefs;
import org.jwildfire.base.mathlib.MathLib;
import org.jwildfire.create.tina.base.Flame;
import org.jwildfire.create.tina.base.raster.AbstractRaster;
import org.jwildfire.create.tina.base.solidrender.LightGlobe;
import org.jwildfire.image.SimpleImage;

/**
 * The visible light globes of a solid flame (LightGlobe.isVisible): a bright core of the globe's size, the light's
 * colour washed towards white, and a glow falling as (r / d)^2, faded smoothly to nothing (a window
 * (1 - (d / R)^2)^2) where it drops below one colour level, so it ends without an edge. Both are hidden where the
 * z-buffer holds a surface nearer than the globe. Added to the finished image, as Campfire draws them
 * (engine/solid.js drawGlobes).
 */
public class LightGlobeRenderer {

  public static boolean isActive(Flame flame) {
    if (!flame.getSolidRenderSettings().isSolidRenderingEnabled()) {
      return false;
    }
    for (LightGlobe globe : flame.getSolidRenderSettings().getGlobes()) {
      if (globe.isVisible() && globe.getSize() > 0.0 && globe.getIntensity() > 0.0) {
        return true;
      }
    }
    return false;
  }

  /**
   * The solid surface under point (pU, pV) of the flame's image (0 to 1 across it), for an image of pWidth x pHeight
   * pixels as the editor shows it: { x, y, z, nx, ny, nz } in the flame's own coordinates, the unit normal turned
   * towards the camera, or null where there is none. Renders a quick copy of the flame (no shadows, no AO) to find it,
   * so it can take a moment: call it off the event thread.
   */
  public static double[] pickSurface(Flame pFlame, Prefs pPrefs, double pU, double pV, int pWidth, int pHeight) {
    if (pFlame == null || !pFlame.getSolidRenderSettings().isSolidRenderingEnabled() || pWidth < 1 || pHeight < 1) {
      return null;
    }
    // at most 640 pixels across: fast, and fine enough to aim with
    double k = Math.min(1.0, 640.0 / Math.max(pWidth, pHeight));
    int w = Math.max(16, (int) Math.round(pWidth * k)), h = Math.max(16, (int) Math.round(pHeight * k));
    Flame flame = pFlame.makeCopy();
    flame.setPixelsPerUnitScale(((double) w / flame.getWidth() + (double) h / flame.getHeight()) * 0.5);
    flame.applyFastOversamplingSettings();
    flame.setSampleDensity(Math.max(25.0, pPrefs.getTinaRenderRealtimeQuality()));
    flame.setMotionBlurLength(0);
    flame.getSolidRenderSettings().setShadowType(org.jwildfire.create.tina.base.solidrender.ShadowType.OFF);
    flame.getSolidRenderSettings().setAoEnabled(false);
    for (LightGlobe globe : flame.getSolidRenderSettings().getGlobes()) {
      globe.setCastShadows(false);
    }
    RenderInfo info = new RenderInfo(w, h, RenderMode.PREVIEW);
    info.setRenderHDR(false);
    info.setRenderZBuffer(false);
    info.setStoreRaster(true);
    FlameRenderer renderer = new FlameRenderer(flame, pPrefs, false, false);
    renderer.setProgressUpdater(null);
    renderer.renderFlame(info);
    return renderer.pickSolidSurface(pU * w, pV * h, 6);
  }

  /**
   * a point in the flame's own coordinates on the raster, as DefaultRenderIterationState plots a solid point:
   * { raster x, raster y, the depth the z-buffer keeps (larger = nearer) }, or null behind the camera
   */
  public static double[] project(FlameRendererView view, Flame flame, double x, double y, double z) {
    double m[][] = view.cameraMatrix;
    double cx = m[0][0] * x + m[1][0] * y + m[2][0] * z + flame.getCamPosX();
    double cy = m[0][1] * x + m[1][1] * y + m[2][1] * z + flame.getCamPosY();
    double cz = m[0][2] * x + m[1][2] * y + m[2][2] * z + flame.getCamPosZ();
    double zr = 1.0 - flame.getCamPerspective() * cz + flame.getCamPosZ();
    if (zr < MathLib.EPSILON) {
      return null;
    }
    double px = cx / zr, py = cy / zr;
    return new double[] { (px * view.cosa + py * view.sina + view.rcX) * view.bws, (py * view.cosa - px * view.sina + view.rcY) * view.bhs, cz * view.bws };
  }

  /**
   * Draws the visible globes into pImage. The image's pixel (x, y) shows raster cell ((x / pScale) * oversample +
   * borderWidth): borderWidth 0 for the editor's previews (FlameRenderer.applyRelief), pScale 2 for a half-size render
   * shown at full size. pWidth, pHeight: the part of the image the render covers.
   */
  public static void apply(Flame flame, FlameRendererView view, AbstractRaster raster, int rasterWidth, int rasterHeight, int borderWidth, int oversample, SimpleImage pImage, int pScale, int pWidth, int pHeight) {
    List<LightGlobe> globes = flame.getSolidRenderSettings().getGlobes();
    double m[][] = view.cameraMatrix;
    ZBufferSample zs = new ZBufferSample();
    boolean withAlpha = flame.isBGTransparency();
    for (LightGlobe globe : globes) {
      if (!globe.isVisible() || !(globe.getSize() > 0.0) || !(globe.getIntensity() > 0.0)) {
        continue;
      }
      double c[] = project(view, flame, globe.getX(), globe.getY(), globe.getZ());
      if (c == null) {
        continue;
      }
      // the radius on screen: a point one size along the camera's x axis
      double s = globe.getSize();
      double e[] = project(view, flame, globe.getX() + s * m[0][0], globe.getY() + s * m[1][0], globe.getZ() + s * m[2][0]);
      if (e == null) {
        continue;
      }
      double ix = (c[0] - borderWidth) / oversample * pScale, iy = (c[1] - borderWidth) / oversample * pScale;
      double rp = Math.max(0.75, Math.hypot(e[0] - c[0], e[1] - c[1]) / oversample * pScale);
      double glow = Math.max(0.0, globe.getGlow()) * Math.min(4.0, globe.getIntensity());
      double reach = Math.max(rp + 1.0, Math.min(0.75 * Math.max(pWidth, pHeight), rp * (1.0 + Math.sqrt(255.0 * glow))));
      double reach2 = reach * reach;
      int x0 = Math.max(0, (int) Math.floor(ix - reach)), x1 = Math.min(pWidth - 1, (int) Math.ceil(ix + reach));
      int y0 = Math.max(0, (int) Math.floor(iy - reach)), y1 = Math.min(pHeight - 1, (int) Math.ceil(iy + reach));
      double cr = Math.min(1.0, globe.getRed()), cg = Math.min(1.0, globe.getGreen()), cb = Math.min(1.0, globe.getBlue());
      // the core: the light's colour washed towards white, as a bright source looks
      double kr = 255.0 * (0.45 + 0.55 * cr), kg = 255.0 * (0.45 + 0.55 * cg), kb = 255.0 * (0.45 + 0.55 * cb);
      for (int y = y0; y <= y1; y++) {
        for (int x = x0; x <= x1; x++) {
          double d = Math.hypot(x + 0.5 - ix, y + 0.5 - iy);
          if (d >= reach) {
            continue;
          }
          // a surface nearer than the globe hides it
          int rx = Math.min(rasterWidth - 1, Math.max(0, (int) ((double) x / pScale * oversample + borderWidth + oversample / 2)));
          int ry = Math.min(rasterHeight - 1, Math.max(0, (int) ((double) y / pScale * oversample + borderWidth + oversample / 2)));
          raster.readZBuffer(rx, ry, zs);
          if (zs.hasZ && zs.z > c[2]) {
            continue;
          }
          double core = Math.min(1.0, Math.max(0.0, rp + 0.5 - d));
          double wnd = 1.0 - d * d / reach2;
          double halo = (d > rp ? glow * (rp * rp) / (d * d) * 0.5 : glow * 0.5) * wnd * wnd;
          int argb = pImage.getARGBValue(x, y);
          int a = (argb >>> 24) & 0xff, r = (argb >>> 16) & 0xff, g = (argb >>> 8) & 0xff, b = argb & 0xff;
          r = (int) Math.min(255.0, r + core * kr + (1.0 - core) * halo * 255.0 * cr);
          g = (int) Math.min(255.0, g + core * kg + (1.0 - core) * halo * 255.0 * cg);
          b = (int) Math.min(255.0, b + core * kb + (1.0 - core) * halo * 255.0 * cb);
          if (withAlpha) {
            a = Math.max(a, (int) Math.round(255.0 * Math.min(1.0, core + halo)));
          }
          else {
            a = 255;
          }
          pImage.setARGB(x, y, a, r, g, b);
        }
      }
    }
  }
}
