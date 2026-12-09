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
 * Trail rendering: besides (or instead of) the points of the chaos game, lines are drawn between them.
 * Each mode has up to two parameters (Flame.trailParam1/2) whose meaning and default depend on the mode.
 */
public enum TrailMode {
  /** normal flame rendering: points only */
  OFF("", 0.0, "", 0.0),
  /** straight lines between consecutive plotted points */
  LINES("", 0.0, "", 0.0),
  /** smooth spline through the last points (cardinal spline); param 1 = tension, 0 = Catmull-Rom, 1 = straight */
  CURVES("Tension", 0.0, "", 0.0),
  /** each step as a circular-ish arc (quadratic Bezier) bowed to one side; param 1 = bend (bulge / length) */
  ARCS("Bend", 0.5, "", 0.0),
  /** line from the point N steps back to the new one; param 1 = N (1 = LINES) */
  CHORDS("Step", 3.0, "", 0.0),
  /** line from a fixed anchor to every new point; params = anchor x, y */
  RAYS("Anchor X", 0.0, "Anchor Y", 0.0),
  /** LINES with a width: points spread across the line; param 1 = width, param 2 = taper (0 even, 1 pointed ends) */
  RIBBONS("Width", 0.05, "Taper", 1.0),
  /** the path the point travels while its xform is applied gradually from 0 to 100 % */
  MOTION("", 0.0, "", 0.0);

  private final String param1Name, param2Name;
  private final double param1Default, param2Default;

  private TrailMode(String pParam1Name, double pParam1Default, String pParam2Name, double pParam2Default) {
    param1Name = pParam1Name;
    param1Default = pParam1Default;
    param2Name = pParam2Name;
    param2Default = pParam2Default;
  }

  /** label of parameter 1 in the editor, "" if the mode has none */
  public String getParam1Name() {
    return param1Name;
  }

  public double getParam1Default() {
    return param1Default;
  }

  /** label of parameter 2 in the editor, "" if the mode has none */
  public String getParam2Name() {
    return param2Name;
  }

  public double getParam2Default() {
    return param2Default;
  }
}
