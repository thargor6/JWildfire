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
package org.jwildfire.create.tina.base;

/**
 * Conformal post-maps, applied to the whole picture (after the post symmetry): every plotted point p is moved
 * to C + S e^(i Rotation) f((p - C) / S), C = the map's centre, S = its scale.
 * <ul>
 * <li>NONE: off</li>
 * <li>DROSTE: Escher's "Print Gallery" spiral: the picture is repeated at the scales Ratio^k (the Droste
 * effect) and twisted so that one turn around the centre goes Twist steps of Ratio inwards</li>
 * <li>LOG: w = log z, rings become horizontal lines and rays vertical lines; repeats every 2 pi upwards</li>
 * <li>EXP: w = exp z, the inverse: horizontal lines become rays, a strip of height 2 pi becomes the plane</li>
 * <li>MOBIUS: w = b z / (b - z), the Moebius map that keeps the centre and its scale and sends the pole b
 * to infinity (and infinity to -b); circles stay circles</li>
 * <li>INVERSION: w = 1 / conj(z), inversion in the circle of radius Scale; inside and outside swap</li>
 * </ul>
 */
public enum ConformalMapType {
  NONE, DROSTE, LOG, EXP, MOBIUS, INVERSION
}
