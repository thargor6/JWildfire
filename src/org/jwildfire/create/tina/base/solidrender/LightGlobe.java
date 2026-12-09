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
package org.jwildfire.create.tina.base.solidrender;

import static org.jwildfire.base.mathlib.MathLib.EPSILON;
import static org.jwildfire.base.mathlib.MathLib.fabs;

import java.io.Serializable;

import org.jwildfire.create.tina.edit.Assignable;

/**
 * A light globe: a point light at (x, y, z) in the flame's own coordinates (solid rendering). Its light fades
 * with the distance d as 1 / (1 + (d / reach)^2), so it has half its strength at the distance reach. When it is
 * visible it is drawn as a glowing ball of the given size (hidden behind nearer surfaces). When it casts shadows
 * it has a cube shadow map (GlobeShadowCalculator). The same light as Campfire's (engine/solid.js), saved under
 * the same attributes (sld_render_globe_*).
 */
@SuppressWarnings("serial")
public class LightGlobe implements Assignable<LightGlobe>, Serializable {
  private double x = 0.0, y = 0.0, z = 0.5;
  private double red = 1.0, green = 0.85, blue = 0.6;
  private double intensity = 1.0;
  private double reach = 1.0;
  private double size = 0.04;
  private double glow = 1.0;
  private boolean visible = true;
  private boolean castShadows = false;
  private double shadowIntensity = 0.8;

  public double getX() { return x; }
  public void setX(double x) { this.x = x; }
  public double getY() { return y; }
  public void setY(double y) { this.y = y; }
  public double getZ() { return z; }
  public void setZ(double z) { this.z = z; }
  public double getRed() { return red; }
  public void setRed(double red) { this.red = red; }
  public double getGreen() { return green; }
  public void setGreen(double green) { this.green = green; }
  public double getBlue() { return blue; }
  public void setBlue(double blue) { this.blue = blue; }
  public double getIntensity() { return intensity; }
  public void setIntensity(double intensity) { this.intensity = intensity; }
  public double getReach() { return reach; }
  public void setReach(double reach) { this.reach = reach; }
  public double getSize() { return size; }
  public void setSize(double size) { this.size = size; }
  public double getGlow() { return glow; }
  public void setGlow(double glow) { this.glow = glow; }
  public boolean isVisible() { return visible; }
  public void setVisible(boolean visible) { this.visible = visible; }
  public boolean isCastShadows() { return castShadows; }
  public void setCastShadows(boolean castShadows) { this.castShadows = castShadows; }
  public double getShadowIntensity() { return shadowIntensity; }
  public void setShadowIntensity(double shadowIntensity) { this.shadowIntensity = shadowIntensity; }

  @Override
  public void assign(LightGlobe pSrc) {
    x = pSrc.x;
    y = pSrc.y;
    z = pSrc.z;
    red = pSrc.red;
    green = pSrc.green;
    blue = pSrc.blue;
    intensity = pSrc.intensity;
    reach = pSrc.reach;
    size = pSrc.size;
    glow = pSrc.glow;
    visible = pSrc.visible;
    castShadows = pSrc.castShadows;
    shadowIntensity = pSrc.shadowIntensity;
  }

  @Override
  public LightGlobe makeCopy() {
    LightGlobe res = new LightGlobe();
    res.assign(this);
    return res;
  }

  @Override
  public boolean isEqual(LightGlobe pSrc) {
    return fabs(x - pSrc.x) <= EPSILON && fabs(y - pSrc.y) <= EPSILON && fabs(z - pSrc.z) <= EPSILON &&
        fabs(red - pSrc.red) <= EPSILON && fabs(green - pSrc.green) <= EPSILON && fabs(blue - pSrc.blue) <= EPSILON &&
        fabs(intensity - pSrc.intensity) <= EPSILON && fabs(reach - pSrc.reach) <= EPSILON &&
        fabs(size - pSrc.size) <= EPSILON && fabs(glow - pSrc.glow) <= EPSILON && visible == pSrc.visible &&
        castShadows == pSrc.castShadows && fabs(shadowIntensity - pSrc.shadowIntensity) <= EPSILON;
  }
}
