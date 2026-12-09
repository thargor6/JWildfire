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

/**
 * Post symmetries that copy the flame in 3D (space groups, polyhedral groups): the renderer drops the points
 * that the cut does not keep and sends every kept point to random copies with copy3D.
 */
public interface Symmetry3D {

  /** points plotted per iteration */
  int getPlotsPerSample();

  /** whether the source point is plotted at all (Cut); always true without the cut */
  boolean keep(double pX, double pY, double pZ);

  /** writes one random copy of (pX, pY, pZ) to pOut; pU1..pU4 are uniform random numbers in [0, 1) */
  void copy3D(double pX, double pY, double pZ, double pU1, double pU2, double pU3, double pU4, double[] pOut);
}
