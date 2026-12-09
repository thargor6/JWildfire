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
package org.jwildfire.create.tina.base;

/**
 * The model a hyperbolic post symmetry tiling is shown in. All three are conformal (angles are true) and are
 * scaled so that the central tile has the same size at the post symmetry centre:
 * <ul>
 * <li>DISK: the Poincare disk, radius Distance (Escher's Circle Limit)</li>
 * <li>HALF_PLANE: the upper half-plane, u = -i z / (1 - z); the boundary is the line Distance / 2 below the
 * centre on the screen and the tiles grow towards the top</li>
 * <li>BAND: the band (strip) model, u = artanh(z); the strip is pi / 2 * Distance high and endless to the
 * left and right</li>
 * </ul>
 */
public enum HyperbolicView {
  DISK, HALF_PLANE, BAND
}
