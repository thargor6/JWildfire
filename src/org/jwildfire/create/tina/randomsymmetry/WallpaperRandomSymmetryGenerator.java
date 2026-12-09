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
import org.jwildfire.create.tina.base.PostSymmetryType;

/** a random wallpaper group, with a cell of a quarter to a half of the view */
public class WallpaperRandomSymmetryGenerator implements RandomSymmetryGenerator {

  @Override
  public String getName() {
    return "Wallpaper groups";
  }

  @Override
  public void addSymmetry(Flame pFlame) {
    List<PostSymmetryType> groups = new ArrayList<PostSymmetryType>();
    for (PostSymmetryType type : PostSymmetryType.values()) {
      if (type.isWallpaperGroup()) {
        groups.add(type);
      }
    }
    pFlame.setPostSymmetryType(groups.get((int) (Math.random() * groups.size())));
    double ppu = pFlame.getPixelsPerUnit() > 0.0 ? pFlame.getPixelsPerUnit() : 50.0;
    double viewWidth = (pFlame.getWidth() > 0 ? pFlame.getWidth() : 800) / ppu;
    pFlame.setPostSymmetryDistance(viewWidth * (0.25 + 0.25 * Math.random()));
    pFlame.setPostSymmetryRotation(Math.random() < 0.5 ? 0.0 : -30.0 + 60.0 * Math.random());
    pFlame.setPostSymmetryCentreX(pFlame.getCentreX());
    pFlame.setPostSymmetryCentreY(pFlame.getCentreY());
    pFlame.setPostSymmetryAspect(0.6 + 0.9 * Math.random());
    pFlame.setPostSymmetryAngle(60.0 + 50.0 * Math.random());
    pFlame.setPostSymmetryOrder(8);
  }
}
