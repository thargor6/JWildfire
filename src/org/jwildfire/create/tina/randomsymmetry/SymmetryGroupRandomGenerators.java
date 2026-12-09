/*
  JWildfire - an image and animation processor written in Java 
  Copyright (C) 1995-2014 Andreas Maschke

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
package org.jwildfire.create.tina.randomsymmetry;

import java.util.ArrayList;
import java.util.List;

import org.jwildfire.create.tina.base.Flame;
import org.jwildfire.create.tina.base.HyperbolicView;
import org.jwildfire.create.tina.base.PostSymmetryType;

/**
 * Random symmetry generators for the symmetry groups added after the wallpaper groups: dihedral rosettes,
 * frieze groups, quasiperiodic and hyperbolic tilings, and one that picks any symmetry group (these and the
 * wallpaper groups). None of them is part of "(All)", so the existing random results stay the same.
 */
public class SymmetryGroupRandomGenerators {

  private static double viewWidth(Flame pFlame) {
    double ppu = pFlame.getPixelsPerUnit() > 0.0 ? pFlame.getPixelsPerUnit() : 50.0;
    return (pFlame.getWidth() > 0 ? pFlame.getWidth() : 800) / ppu;
  }

  private static double viewHeight(Flame pFlame) {
    double ppu = pFlame.getPixelsPerUnit() > 0.0 ? pFlame.getPixelsPerUnit() : 50.0;
    return (pFlame.getHeight() > 0 ? pFlame.getHeight() : 600) / ppu;
  }

  /** the cut settings: on with probability pCutChance, a thin gap now and then */
  private static void randomCut(Flame pFlame, double pCutChance, double pGapScale) {
    pFlame.setPostSymmetryCut(Math.random() < pCutChance);
    pFlame.setPostSymmetryCutAngle(Math.random() * 360.0);
    pFlame.setPostSymmetryCutOffset(0.15 + 0.5 * Math.random());
    pFlame.setPostSymmetryGap(pFlame.isPostSymmetryCut() && Math.random() < 0.35 ? pGapScale * (0.5 + Math.random()) : 0.0);
  }

  public static class Dihedral implements RandomSymmetryGenerator {
    @Override
    public String getName() {
      return "Dihedral";
    }

    @Override
    public void addSymmetry(Flame pFlame) {
      pFlame.setPostSymmetryType(PostSymmetryType.DIHEDRAL);
      pFlame.setPostSymmetryOrder(3 + (int) (Math.random() * 10.0));
      pFlame.setPostSymmetryCentreX(pFlame.getCentreX());
      pFlame.setPostSymmetryCentreY(pFlame.getCentreY());
      pFlame.setPostSymmetryRotation(Math.random() * 180.0);
      randomCut(pFlame, 0.5, 0.01 * viewWidth(pFlame));
    }
  }

  public static class Frieze implements RandomSymmetryGenerator {
    @Override
    public String getName() {
      return "Frieze groups";
    }

    @Override
    public void addSymmetry(Flame pFlame) {
      List<PostSymmetryType> groups = new ArrayList<PostSymmetryType>();
      for (PostSymmetryType type : PostSymmetryType.values()) {
        if (type.isFriezeGroup()) {
          groups.add(type);
        }
      }
      pFlame.setPostSymmetryType(groups.get((int) (Math.random() * groups.size())));
      double w = viewWidth(pFlame);
      pFlame.setPostSymmetryDistance(w * (0.2 + 0.25 * Math.random()));
      pFlame.setPostSymmetryRotation(Math.random() < 0.6 ? 0.0 : (Math.random() < 0.5 ? 90.0 : -30.0 + 60.0 * Math.random()));
      pFlame.setPostSymmetryCentreX(pFlame.getCentreX());
      pFlame.setPostSymmetryCentreY(pFlame.getCentreY());
      pFlame.setPostSymmetryOrder(8);
      randomCut(pFlame, 0.4, 0.01 * w);
    }
  }

  public static class Quasiperiodic implements RandomSymmetryGenerator {
    @Override
    public String getName() {
      return "Quasiperiodic";
    }

    @Override
    public void addSymmetry(Flame pFlame) {
      PostSymmetryType[] types = { PostSymmetryType.QUASI_5, PostSymmetryType.QUASI_8, PostSymmetryType.QUASI_10, PostSymmetryType.QUASI_12 };
      pFlame.setPostSymmetryType(types[(int) (Math.random() * types.length)]);
      double w = viewWidth(pFlame);
      pFlame.setPostSymmetryDistance(w * (0.08 + 0.1 * Math.random()));
      pFlame.setPostSymmetryRotation(Math.random() * 360.0);
      pFlame.setPostSymmetryCentreX(pFlame.getCentreX());
      pFlame.setPostSymmetryCentreY(pFlame.getCentreY());
      pFlame.setPostSymmetryOrder(8);
      // half of them symmetric about the centre, the others another member of the family
      pFlame.setPostSymmetryPhason(Math.random() < 0.5 ? 0.0 : Math.random());
      pFlame.setPostSymmetryPhasonAngle(Math.random() * 360.0 - 180.0);
      // always cut: without it the copies pile up into a bright, washed out texture
      randomCut(pFlame, 1.0, 0.004 * w);
    }
  }

  public static class Hyperbolic implements RandomSymmetryGenerator {
    private static final int[][] PQ = { { 7, 3 }, { 3, 7 }, { 4, 5 }, { 5, 4 }, { 6, 4 }, { 4, 6 }, { 8, 3 }, { 3, 8 }, { 5, 5 }, { 6, 6 }, { 8, 4 } };

    @Override
    public String getName() {
      return "Hyperbolic";
    }

    @Override
    public void addSymmetry(Flame pFlame) {
      pFlame.setPostSymmetryType(Math.random() < 0.5 ? PostSymmetryType.HYPERBOLIC : PostSymmetryType.HYPERBOLIC_M);
      int[] pq = PQ[(int) (Math.random() * PQ.length)];
      pFlame.setPostSymmetryHyperP(pq[0]);
      pFlame.setPostSymmetryHyperQ(pq[1]);
      double vh = viewHeight(pFlame), r;
      double v = Math.random();
      pFlame.setPostSymmetryPan(0.0);
      pFlame.setPostSymmetryPanAngle(0.0);
      pFlame.setPostSymmetryCentreX(pFlame.getCentreX());
      if (v < 0.6) {
        // the disk fills most of the view
        pFlame.setPostSymmetryHyperView(HyperbolicView.DISK);
        r = 0.48 * Math.min(viewWidth(pFlame), vh);
        pFlame.setPostSymmetryRotation(Math.random() * 360.0);
        pFlame.setPostSymmetryCentreY(pFlame.getCentreY());
      }
      else if (v < 0.8) {
        // the central tile at the flame, the half-plane's boundary line (Distance / 2 below it) near the
        // bottom of the view
        pFlame.setPostSymmetryHyperView(HyperbolicView.HALF_PLANE);
        r = 0.7 * vh;
        pFlame.setPostSymmetryRotation(0.0);
        pFlame.setPostSymmetryCentreY(pFlame.getCentreY());
      }
      else {
        // the band fills the height of the view
        pFlame.setPostSymmetryHyperView(HyperbolicView.BAND);
        r = 0.9 * vh / (0.5 * Math.PI);
        pFlame.setPostSymmetryRotation(0.0);
        pFlame.setPostSymmetryCentreY(pFlame.getCentreY());
      }
      pFlame.setPostSymmetryDistance(r);
      pFlame.setPostSymmetryOrder(8);
      // mostly cut: without it the overlapping copies easily wash out (always in the half-plane and band, which
      // hold many more tiles)
      randomCut(pFlame, v < 0.6 ? 0.8 : 1.0, 0.008 * r);
    }
  }

  /**
   * A random space group (any of the 230), cell a third of the view or more (larger for groups with many
   * operations), sometimes with Cut. Best with 3D flames and a tilted
   * camera; with a flat camera the crystal is seen as its projection along z.
   */
  public static class SpaceGroups implements RandomSymmetryGenerator {
    @Override
    public String getName() {
      return "Space groups";
    }

    @Override
    public void addSymmetry(Flame pFlame) {
      pFlame.setPostSymmetryType(PostSymmetryType.SPACE_GROUP);
      int group = 1 + (int) (Math.random() * 230.0);
      pFlame.setPostSymmetrySpaceGroup(group);
      double w = viewWidth(pFlame);
      // groups with many operations put many copies in each cell: a larger cell keeps them from washing out
      double crowd = Math.cbrt(org.jwildfire.create.tina.render.SpaceGroupData.getOperationCount(group) / 4.0);
      pFlame.setPostSymmetryDistance(Math.min(1.2 * w, w * (0.25 + 0.2 * Math.random()) * Math.max(1.0, crowd)));
      pFlame.setPostSymmetryAspect(0.7 + 0.6 * Math.random());
      pFlame.setPostSymmetryCRatio(0.7 + 0.8 * Math.random());
      pFlame.setPostSymmetryAngle(95.0 + 20.0 * Math.random());
      pFlame.setPostSymmetryRotation(Math.random() < 0.5 ? 0.0 : Math.random() * 90.0);
      pFlame.setPostSymmetryCentreX(pFlame.getCentreX());
      pFlame.setPostSymmetryCentreY(pFlame.getCentreY());
      pFlame.setPostSymmetryLayers(1);
      pFlame.setPostSymmetryOrder(8);
      pFlame.setPostSymmetryCut(Math.random() < 0.3);
      pFlame.setPostSymmetryCutAngle(Math.random() * 360.0);
      pFlame.setPostSymmetryCutOffset(0.15 + 0.3 * Math.random());
      pFlame.setPostSymmetryGap(0.0);
    }
  }

  /**
   * A random polyhedral group (tetrahedral, octahedral, icosahedral, with or without mirrors) about the flame's
   * centre, seen along a 2-, 3-, 4- or 5-fold axis or turned at random; mostly with Cut.
   */
  public static class Polyhedral implements RandomSymmetryGenerator {
    private static final PostSymmetryType[] TYPES = { PostSymmetryType.POLY_T, PostSymmetryType.POLY_TD, PostSymmetryType.POLY_TH, PostSymmetryType.POLY_O, PostSymmetryType.POLY_OH,
        PostSymmetryType.POLY_I, PostSymmetryType.POLY_IH };

    @Override
    public String getName() {
      return "Polyhedral";
    }

    @Override
    public void addSymmetry(Flame pFlame) {
      PostSymmetryType t = TYPES[(int) (Math.random() * TYPES.length)];
      pFlame.setPostSymmetryType(t);
      boolean ico = t == PostSymmetryType.POLY_I || t == PostSymmetryType.POLY_IH;
      double v = Math.random();
      if (v < 0.25) {
        // 2-fold (4-fold for O) axis towards the viewer
        pFlame.setPostSymmetryRotation(0.0);
        pFlame.setPostSymmetryTilt(0.0);
      }
      else if (v < 0.5) {
        // 3-fold axis (1, 1, 1) towards the viewer
        pFlame.setPostSymmetryRotation(45.0);
        pFlame.setPostSymmetryTilt(Math.toDegrees(Math.atan(Math.sqrt(2.0))));
      }
      else if (v < 0.7 && ico) {
        // 5-fold axis (0, 1, phi) towards the viewer
        pFlame.setPostSymmetryRotation(0.0);
        pFlame.setPostSymmetryTilt(Math.toDegrees(Math.atan(2.0 / (1.0 + Math.sqrt(5.0)))));
      }
      else {
        pFlame.setPostSymmetryRotation(Math.random() * 360.0);
        pFlame.setPostSymmetryTilt(Math.random() * 180.0 - 90.0);
      }
      pFlame.setPostSymmetryCentreX(pFlame.getCentreX());
      pFlame.setPostSymmetryCentreY(pFlame.getCentreY());
      pFlame.setPostSymmetryOrder(8);
      // mostly cut: the copies of a flat flame lie on planes through the centre and wash out where they cross
      randomCut(pFlame, 0.7, 0.01 * Math.min(viewWidth(pFlame), viewHeight(pFlame)));
    }
  }

  /** any symmetry group: wallpaper (two in five), frieze, dihedral, quasiperiodic or hyperbolic */
  public static class AllGroups implements RandomSymmetryGenerator {
    @Override
    public String getName() {
      return "All symmetry groups";
    }

    @Override
    public void addSymmetry(Flame pFlame) {
      double r = Math.random();
      RandomSymmetryGenerator g;
      if (r < 0.4) {
        g = new WallpaperRandomSymmetryGenerator();
      }
      else if (r < 0.55) {
        g = new Frieze();
      }
      else if (r < 0.7) {
        g = new Dihedral();
      }
      else if (r < 0.85) {
        g = new Quasiperiodic();
      }
      else {
        g = new Hyperbolic();
      }
      g.addSymmetry(pFlame);
    }
  }
}
