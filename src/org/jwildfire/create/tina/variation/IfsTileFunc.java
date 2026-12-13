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
package org.jwildfire.create.tina.variation;

import org.jwildfire.base.Tools;
import org.jwildfire.create.tina.base.Layer;
import org.jwildfire.create.tina.base.XForm;
import org.jwildfire.create.tina.base.XYZPoint;
/**
 * ifs_tile v1.2.2 - self-similar tiles from IFStile (by Dmitry Mekhontsev, https://ifstile.com).
 *
 * preset 1..50 picks one of the sample files that come with IFStile (built in), seed picks the tile in it;
 * the spec resource takes a pasted .aifs file (IFStile's own text format, interpreted here), an IFStile
 * name such as [a2.b2-b.2a.b2]B4[x^4+x^2-2x+1] (searched for tiles), or pasted IFStile flames.
 *
 * Every tile gets its neighbour graph (as in IFStile): exact outline, boundary dimension and the neighbour
 * count, which reproduce the "1.065465_88" names of IFStile's files. Tiles in 1, 2 or 3 dimensions.
 *
 * The sample .aifs files are IFStile's (by Dmitry Mekhontsev, https://ifstile.com); they are embedded
 * unchanged so the presets work without IFStile installed.
 *
 * Written in the Java 1.4 dialect accepted by the Janino build bundled with JWildfire, so it can be
 * pasted unchanged into custom_wf_full.
 */
public class IfsTileFunc extends VariationFunc {
  private static final long serialVersionUID = 1L;

  private static final String RESSOURCE_SPEC = "spec";
  private static final String RESSOURCE_PRESET_REFERENCE = "preset_reference";

  private static final String PARAM_PRESET = "preset";
  private static final String PARAM_SEED = "seed";
  private static final String PARAM_GRAPH = "graph";
  private static final String PARAM_CONNECTED = "connected";
  private static final String PARAM_ROOT = "root";
  private static final String PARAM_RANGE = "range";
  private static final String PARAM_TRIES = "tries";
  private static final String PARAM_SET = "set";
  private static final String PARAM_MODE = "mode";
  private static final String PARAM_LEVEL = "level";
  private static final String PARAM_SIZE = "size";
  private static final String PARAM_ROTATE = "rotate";
  private static final String PARAM_GAP = "gap";
  private static final String PARAM_EDGES = "edges";
  private static final String PARAM_DIRECT_COLOR = "direct_color";
  private static final String PARAM_DC_LEVEL = "dc_level";
  private static final String PARAM_DC_SCALE = "dc_scale";
  private static final String PARAM_DC_OFFSET = "dc_offset";
  private static final String PARAM_DC_WRAP = "dc_wrap";
  private static final String PARAM_DC_BLEND = "dc_blend";

  // the search-only parameters (preset 0 with a typed family name) come last
  private static final String[] paramNames = {PARAM_PRESET, PARAM_SEED, PARAM_SET, PARAM_MODE, PARAM_LEVEL, PARAM_SIZE, PARAM_ROTATE,
      PARAM_GAP, PARAM_EDGES, PARAM_DIRECT_COLOR, PARAM_DC_LEVEL, PARAM_DC_SCALE, PARAM_DC_OFFSET, PARAM_DC_WRAP, PARAM_DC_BLEND,
      PARAM_GRAPH, PARAM_CONNECTED, PARAM_ROOT, PARAM_RANGE, PARAM_TRIES};
  // shown while preset > 0: everything but the search-only parameters
  private static final String[] paramNamesLibrary = {PARAM_PRESET, PARAM_SEED, PARAM_SET, PARAM_MODE, PARAM_LEVEL, PARAM_SIZE,
      PARAM_ROTATE, PARAM_GAP, PARAM_EDGES, PARAM_DIRECT_COLOR, PARAM_DC_LEVEL, PARAM_DC_SCALE, PARAM_DC_OFFSET, PARAM_DC_WRAP,
      PARAM_DC_BLEND};

  private static final String[] ressourceNames = {RESSOURCE_SPEC, RESSOURCE_PRESET_REFERENCE};

  public static final int MODE_ITERATE = 0;
  public static final int MODE_FILL = 1;
  public static final int MODE_MAP = 2;

  public static final int DC_OFF = 0;
  public static final int DC_TYPE = 1;
  public static final int DC_PIECE = 2;
  public static final int DC_ORIENT = 3;
  public static final int DC_RANDOM = 4;
  public static final int DC_SUPER = 5;
  public static final int DC_CENTRE = 6;
  public static final int DC_RADIAL = 7;
  public static final int DC_EDGE = 8;
  public static final int DC_ADDRESS = 9;
  public static final int DC_SIZE = 10;
  public static final int DC_MAX = 10;


  /**
   * checked tiles of number-ring families: {label, spec}, used when such a family is typed by name. Each spec carries checked tiles ("#tile" lines: rotation index and offset
   * per piece), sorted from the smoothest boundary to the most crinkled; seeds past them come from the live search.
   */
  static final String[][] RING_TILES = {
      {"(use the spec text)", ""},
      {"Koch snowflake  x^2-3x+3", "[a.6a2]C6[x^2-3x+3]\n#tile 4 0 0 | 3 1 -1 | 5 -1 1 | 0 -2 1 | 2 1 0 | 1 2 -1 | 2 -1 0\n#tile 3 0 0 | 4 -1 1 | 0 1 -1 | 1 -1 1 | 2 -1 1 | 3 1 -1 | 2 1 -1\n#tile 3 0 0 | 4 -1 1 | 0 1 -1 | 0 1 0 | 2 -1 1 | 3 1 -1 | 5 -1 1\n#tile 3 0 0 | 0 -1 0 | 5 -1 0 | 3 1 0 | 2 -1 1 | 5 1 0 | 2 1 -1\n#tile 3 0 0 | 4 -1 1 | 5 -1 0 | 1 -1 1 | 2 -1 1 | 5 1 0 | 2 1 -1\n#tile 3 0 0 | 4 -1 1 | 0 1 -1 | 1 -1 1 | 2 -1 1 | 5 1 0 | 2 1 -1\n#tile 3 0 0 | 4 -1 1 | 0 1 -1 | 0 1 0 | 2 -1 1 | 3 1 -1 | 2 1 -1\n#tile 3 0 0 | 0 -1 0 | 3 -1 1 | 2 -2 1 | 2 -1 1 | 0 -1 1 | 1 -1 0\n#tile 3 0 0 | 0 -1 0 | 0 1 -1 | 1 -1 1 | 1 1 0 | 3 1 -1 | 2 1 -1\n#tile 3 0 0 | 0 -1 0 | 3 -1 1 | 2 -2 1 | 2 -1 1 | 0 -1 1 | 2 1 -1\n#tile 3 0 0 | 5 -2 1 | 0 1 -1 | 1 -1 1 | 2 -1 1 | 5 1 0 | 5 -1 1\n#tile 3 0 0 | 5 -2 1 | 0 1 -1 | 1 -1 1 | 1 1 0 | 5 1 0 | 2 1 -1\n#tile 3 0 0 | 0 -1 0 | 0 1 -1 | 1 -1 1 | 1 1 0 | 5 1 0 | 2 1 -1\n#tile 3 0 0 | 0 -4 3 | 5 -1 0 | 1 -1 1 | 4 -1 3 | 4 2 -1 | 0 1 1"},
      {"Fudgeflake / terdragon  x^2-3x+3", "[3a]C6[x^2-3x+3]\n#tile 5 0 0 | 5 -2 1 | 2 1 0\n#tile 0 0 0 | 3 1 -1 | 3 2 -1\n#tile 2 0 0 | 0 -2 1 | 2 -2 0\n#tile 1 0 0 | 3 1 -1 | 1 -1 0\n#tile 0 0 0 | 4 -2 0 | 4 -4 0\n#tile 2 0 0 | 5 -2 1 | 2 -2 0\n#tile 3 -1 0 | 0 1 -1 | 3 -1 1\n#tile 1 0 0 | 3 1 -1 | 2 -1 0\n#tile 2 0 0 | 4 -1 0 | 2 -2 0\n#tile 4 1 -1 | 4 -1 1 | 1 0 0\n#tile 5 0 0 | 3 -1 0 | 4 2 -1\n#tile 4 0 -1 | 0 2 -1 | 4 1 -1\n#tile 3 -3 2 | 0 -1 1 | 1 2 -2\n#tile 4 0 0 | 4 1 -1 | 2 -1 0"},
      {"Gosper island  x^2-5x+7", "[7a]C6[x^2-5x+7]\n#tile 3 0 0 | 4 -2 1 | 5 -3 1 | 0 3 -1 | 5 2 -1 | 4 -1 0 | 5 1 0\n#tile 0 0 0 | 2 3 -1 | 0 -2 1 | 4 -1 1 | 0 2 -1 | 4 2 -1 | 2 2 -1\n#tile 3 0 0 | 4 -2 1 | 5 -1 0 | 1 -2 1 | 2 -2 1 | 5 1 0 | 2 2 -1\n#tile 0 0 0 | 4 5 -2 | 0 -2 1 | 4 -1 1 | 2 1 -1 | 4 2 -1 | 2 2 -1\n#tile 0 0 1 | 2 3 -1 | 0 -2 1 | 4 -1 1 | 0 2 -1 | 4 2 -1 | 2 2 -1\n#tile 3 0 0 | 1 2 -1 | 0 -2 1 | 4 -1 1 | 0 2 -1 | 4 2 -1 | 3 3 -1\n#tile 0 0 1 | 2 3 -1 | 0 -2 1 | 4 -1 1 | 0 2 -1 | 4 2 -1 | 4 1 0\n#tile 0 0 0 | 2 3 -1 | 0 -2 1 | 4 -1 1 | 2 1 -1 | 4 2 -1 | 2 2 -1\n#tile 0 0 0 | 2 3 -1 | 0 -2 1 | 4 -1 1 | 4 4 -2 | 4 2 -1 | 2 2 -1\n#tile 0 0 1 | 2 3 -1 | 0 -2 1 | 5 2 -1 | 0 2 -1 | 5 3 -1 | 3 3 -1\n#tile 2 0 0 | 1 2 -1 | 0 -2 1 | 4 -1 1 | 0 2 -1 | 4 2 -1 | 3 3 -1\n#tile 2 0 0 | 2 3 -1 | 0 -2 1 | 4 -1 1 | 4 -3 1 | 4 2 -1 | 2 2 -1\n#tile 0 0 0 | 3 1 0 | 0 -2 1 | 3 -3 2 | 1 3 -1 | 4 2 -1 | 4 1 0\n#tile 4 0 0 | 1 2 -1 | 0 -2 1 | 4 -1 1 | 0 2 -1 | 5 3 -1 | 3 3 -1"},
      {"Twin dragon  x^2-2x+2", "[2a]C4[x^2-2x+2]\n#tile 3 -2 1 | 2 -1 -1\n#tile 1 0 0 | 2 -1 -1\n#tile 1 0 0 | 0 -1 -2"},
      {"Tame twin dragon  x^2-x+2", "[2a]C2[x^2-x+2]\n#tile 0 0 0 | 1 -1 0"},
      {"Pinwheel family  x^2-4x+5", "[5a]C4[x^2-4x+5]\n#tile 3 0 1 | 3 -1 1 | 3 3 -1 | 3 1 -1 | 3 2 -1\n#tile 2 0 0 | 3 2 -1 | 3 -2 1 | 2 -3 1 | 2 3 -1\n#tile 0 0 0 | 3 1 0 | 3 -2 1 | 3 -1 0 | 1 -2 1\n#tile 0 0 0 | 1 1 -1 | 3 3 -1 | 3 1 -1 | 0 1 -1\n#tile 2 0 0 | 2 -1 0 | 0 2 -1 | 0 -1 0 | 0 -2 1\n#tile 3 0 0 | 2 -1 1 | 0 -1 1 | 2 -3 1 | 2 3 -1\n#tile 3 0 0 | 3 3 -1 | 1 3 -1 | 2 2 -1 | 2 -2 1\n#tile 1 0 0 | 2 2 -1 | 0 -1 0 | 2 -1 0 | 3 -1 0\n#tile 2 0 0 | 3 -3 1 | 3 1 -1 | 1 -3 1 | 3 -1 1\n#tile 0 0 0 | 2 2 -1 | 0 -1 0 | 2 -1 0 | 3 -1 0\n#tile 0 0 0 | 2 2 -1 | 1 2 -1 | 2 -1 0 | 3 -1 0\n#tile 0 0 0 | 2 1 0 | 3 2 -1 | 0 2 -1 | 3 1 0\n#tile 0 0 0 | 3 -2 1 | 2 -2 2 | 3 -4 2 | 2 -1 1\n#tile 2 0 0 | 1 3 -1 | 3 3 -1 | 2 -3 1 | 2 3 -1"},
      {"x^2+2", "[2a]C2[x^2+2]\n#tile 0 0 0 | 1 -1 0"},
      {"Rauzy fractal  x^3-x^2-x-1", "[a.a2.a3]C2[x^3-x^2-x-1]\n#tile 0 0 0 0 | 0 0 1 -1 | 1 -1 1 0\n#tile 0 0 0 0 | 1 -1 2 -1 | 1 -1 1 0\n#tile 1 0 -1 -1 | 0 0 1 -1 | 1 -1 1 0\n#tile 0 0 0 0 | 0 1 0 1 | 0 -1 -1 0\n#tile 1 1 0 0 | 0 -2 -1 -1 | 1 -1 0 0\n#tile 0 0 -1 0 | 0 1 -1 0 | 0 0 -1 0\n#tile 0 0 0 0 | 1 0 1 0 | 1 -1 1 0\n#tile 1 1 1 1 | 1 0 0 0 | 0 -1 0 0\n#tile 1 0 0 0 | 1 -1 0 1 | 0 1 1 1\n#tile 1 1 1 1 | 1 2 3 2 | 0 -1 0 0\n#tile 1 0 0 0 | 1 1 0 -2 | 1 1 -2 -2"},
      {"x^3-2", "[4a3]C2[x^3-2]\n#tile 1 0 -1 0 | 1 -1 0 0 | 1 1 0 0 | 0 0 1 0\n#tile 1 -1 -1 0 | 0 0 0 0 | 1 -1 0 0 | 1 0 -1 0\n#tile 1 0 1 0 | 0 0 1 0 | 1 -1 1 0 | 1 1 -1 0\n#tile 1 1 3 0 | 1 -4 -2 0 | 1 -1 0 0 | 1 0 -1 0\n#tile 1 0 -1 0 | 1 -1 0 0 | 1 1 0 0 | 1 -2 3 0\n#tile 0 -1 0 0 | 0 0 -1 0 | 0 0 0 0 | 1 1 -1 0\n#tile 1 1 1 0 | 0 0 0 0 | 1 -1 0 0 | 1 0 -1 0\n#tile 1 1 2 0 | 1 1 1 0 | 1 0 0 0 | 0 0 -1 0\n#tile 0 0 -3 0 | 1 -1 0 0 | 1 1 0 0 | 1 -2 3 0\n#tile 1 1 3 0 | 1 -4 -2 0 | 1 -1 -2 0 | 1 0 -1 0\n#tile 0 -1 -1 0 | 0 0 0 0 | 1 -1 0 0 | 1 0 -1 0\n#tile 0 0 0 0 | 1 -1 0 0 | 1 -1 -2 2 | 0 2 -2 2\n#tile 1 1 0 0 | 0 0 2 0 | 1 0 1 0 | 1 1 1 0\n#tile 0 0 0 0 | 1 1 -1 0 | 1 -1 1 -1 | 0 0 0 1"},
      {"x^3+2x-1", "[2a.a3]C2[x^3+2x-1]\n#tile 0 0 0 0 | 1 -1 1 1 | 0 -1 1 1\n#tile 1 -1 -1 0 | 1 -2 -1 -1 | 0 0 0 0\n#tile 0 0 0 0 | 1 -1 1 1 | 1 0 0 1\n#tile 0 -2 0 -1 | 1 1 1 0 | 1 -2 0 -1"},
      {"x^3+3x-1", "[3a.a3]C2[x^3+3x-1]\n#tile 1 0 0 1 | 1 0 1 -1 | 1 0 1 0 | 1 1 0 1\n#tile 0 0 0 0 | 1 0 1 -1 | 1 0 1 0 | 0 -1 0 0\n#tile 0 0 0 0 | 1 0 1 -1 | 1 0 1 0 | 1 1 0 1\n#tile 0 0 0 0 | 0 0 0 -1 | 1 0 1 0 | 1 2 0 1\n#tile 1 0 0 1 | 0 0 0 -1 | 1 0 1 0 | 1 2 0 1\n#tile 0 0 0 0 | 0 0 0 -1 | 0 0 -1 1 | 1 2 0 1\n#tile 1 0 0 1 | 1 0 1 -1 | 1 0 1 0 | 0 -1 0 0\n#tile 0 0 0 0 | 1 0 1 -1 | 0 0 -1 1 | 0 -1 0 0\n#tile 0 0 0 0 | 1 0 1 -1 | 0 0 -1 1 | 1 1 0 1"},
      {"x^3+x^2-1", "[a2.a3]C2[x^3+x^2-1]\n#tile 0 1 0 -2 | 1 0 0 1\n#tile 1 0 0 0 | 1 0 0 1\n#tile 1 1 0 -3 | 0 -1 -1 1\n#tile 0 1 0 -2 | 0 -1 -1 1"},
      {"x^3+x-1", "[a.a3]C2[x^3+x-1]\n#tile 0 1 0 -2 | 1 0 0 1\n#tile 1 1 0 0 | 0 0 0 0\n#tile 1 0 0 0 | 1 0 0 1"},
      {"x^3-2x^2+x+1", "[a.2a2.a3]C2[x^3-2x^2+x+1]\n#tile 1 0 0 0 | 1 0 -1 1 | 1 1 0 0 | 1 -1 1 0\n#tile 1 0 0 0 | 0 -1 -1 1 | 0 0 -1 0 | 1 0 -1 1\n#tile 1 0 0 0 | 1 0 -1 1 | 0 -1 0 1 | 1 -1 1 0\n#tile 0 2 -1 1 | 1 1 -2 1 | 1 0 1 -1 | 1 0 0 0\n#tile 0 0 0 1 | 1 0 -1 1 | 0 -1 0 1 | 1 -1 1 0\n#tile 1 0 0 0 | 0 -1 -1 0 | 1 1 1 0 | 1 0 1 -1\n#tile 0 0 0 1 | 0 0 1 0 | 0 -1 0 1 | 1 -1 1 0\n#tile 0 2 -1 1 | 1 1 -2 1 | 1 0 1 -1 | 0 1 0 0\n#tile 1 0 0 0 | 0 -1 0 2 | 0 -1 0 1 | 1 -1 0 0\n#tile 1 0 0 0 | 0 0 1 1 | 1 0 0 1 | 0 1 1 0\n#tile 0 -1 -2 1 | 0 -1 -1 0 | 1 1 1 0 | 1 0 1 -1\n#tile 0 -1 -2 1 | 1 0 -1 1 | 1 1 1 0 | 1 0 1 -1"},
      {"x^3-x^2+2x-1", "[a.a2.a4]C2[x^3-x^2+2x-1]\n#tile 0 0 0 0 | 0 0 -1 2 | 0 -1 1 1\n#tile 1 -1 2 -2 | 1 -1 0 -1 | 0 0 0 0\n#tile 0 0 1 0 | 0 -1 0 0 | 1 0 0 0\n#tile 1 0 0 0 | 0 1 -1 1 | 0 1 0 1\n#tile 1 -2 1 -1 | 0 0 0 0 | 1 -4 1 -2\n#tile 1 0 2 -2 | 0 -1 0 0 | 1 0 0 0\n#tile 0 0 0 0 | 1 -1 1 1 | 0 -1 1 1\n#tile 1 -2 1 -1 | 1 -1 0 0 | 1 -4 1 -2\n#tile 0 0 -1 0 | 1 -1 -1 0 | 1 -2 1 -1\n#tile 1 0 0 0 | 0 1 -2 2 | 1 -2 -1 -1\n#tile 1 -2 1 -1 | 1 -1 0 -1 | 0 0 0 0\n#tile 0 -1 1 0 | 0 0 0 0 | 0 -2 1 -1\n#tile 0 0 1 0 | 1 -2 1 2 | 1 0 0 0\n#tile 0 0 0 0 | 1 1 -1 1 | 1 0 -1 0"},
      {"x^3-x^2+x+1", "[a.a2.a3]C2[x^3-x^2+x+1]\n#tile 1 0 0 0 | 1 -1 0 0 | 1 0 -1 0\n#tile 1 0 0 0 | 1 -1 0 0 | 0 -1 0 -1\n#tile 0 1 -1 1 | 0 0 0 0 | 0 -1 0 0\n#tile 1 0 0 0 | 0 -1 -1 0 | 1 0 -1 0\n#tile 0 0 0 -1 | 0 1 -1 0 | 0 1 -1 0\n#tile 1 0 -1 0 | 0 -1 -1 0 | 1 0 -1 0\n#tile 1 0 0 0 | 1 -1 1 -1 | 0 1 -1 0\n#tile 0 3 -2 2 | 1 -1 1 -1 | 1 -1 0 0\n#tile 0 0 1 -1 | 1 0 0 0 | 1 -1 1 -1\n#tile 0 -1 -2 -2 | 1 -1 0 0 | 1 0 -1 0\n#tile 0 0 0 -1 | 1 -1 1 -1 | 0 1 -1 0"},
      {"IFStile [a2.b2-b.2a.b2]B4[x^4+x^2-2x+1] (your 17 tiles)", "[a2.b2-b.2a.b2]B4[x^4+x^2-2x+1]\n#tile 1 0 -1 0 0 | 3 0 0 0 0 | 2 -1 0 -1 1 | 3 -1 0 -1 1 | 0 0 0 0 0 | 2 -1 0 -1 1\n#tile 1 1 1 -2 1 | 0 0 0 0 0 | 2 -1 0 -1 1 | 2 0 -1 1 0 | 1 -1 0 1 0 | 2 0 0 -1 1\n#tile 1 0 -1 0 0 | 3 0 0 0 0 | 0 0 0 0 0 | 2 -1 0 -1 1 | 3 -1 -1 0 1 | 0 -1 0 -1 1\n#tile 0 1 1 -2 1 | 1 1 -1 0 0 | 1 0 0 0 0 | 2 0 -1 1 0 | 0 -1 0 -1 1 | 1 0 -2 1 0\n#tile 1 1 1 -2 1 | 0 0 0 0 0 | 2 -1 0 -1 1 | 0 -1 0 -1 1 | 1 -1 0 1 0 | 2 0 0 -1 1\n#tile 1 1 1 -2 1 | 0 0 0 0 0 | 2 -1 0 -1 1 | 0 -1 0 -1 1 | 3 0 -1 -1 1 | 2 0 0 -1 1\n#tile 1 0 1 -1 0 | 1 0 -1 0 0 | 2 -1 0 0 1 | 2 0 -1 1 0 | 3 0 0 -1 1 | 0 -1 0 0 0\n#tile 1 1 1 -2 1 | 0 0 0 0 0 | 0 0 -1 1 0 | 2 0 -1 1 0 | 1 -1 0 1 0 | 2 0 0 -1 1\n#tile 1 1 1 -2 1 | 0 0 0 0 0 | 2 -1 0 -1 1 | 0 -1 0 -1 1 | 1 -1 0 1 0 | 0 -1 -1 1 0\n#tile 1 1 1 -2 1 | 0 0 0 0 0 | 0 0 -1 1 0 | 0 -1 0 -1 1 | 1 -1 0 1 0 | 2 0 0 -1 1\n#tile 1 0 -1 0 0 | 3 0 0 0 0 | 0 0 -1 0 0 | 3 -1 0 -1 1 | 0 0 0 0 0 | 2 -1 0 -1 1\n#tile 1 0 -1 0 0 | 3 0 0 0 0 | 0 0 -1 0 0 | 3 -1 0 -1 1 | 0 0 0 0 0 | 0 0 -1 0 0\n#tile 1 1 1 -2 1 | 0 0 0 0 0 | 0 0 -1 1 0 | 0 -1 0 -1 1 | 1 -1 0 1 0 | 0 -1 -1 1 0\n#tile 1 1 1 -2 1 | 0 0 0 0 0 | 2 -1 0 -1 1 | 2 0 -1 1 0 | 1 -1 0 1 0 | 0 -1 -1 1 0\n#tile 1 0 1 -1 0 | 1 0 -1 0 0 | 0 0 -1 0 0 | 2 0 -1 1 0 | 3 0 0 -1 1 | 0 -1 0 0 0\n#tile 1 0 -1 0 0 | 3 0 0 0 0 | 2 -1 0 -1 1 | 3 -1 0 -1 1 | 0 0 0 0 0 | 0 0 -1 0 0\n#tile 1 1 1 -2 1 | 0 0 0 0 0 | 0 0 -1 1 0 | 0 -1 0 -1 1 | 3 0 -1 -1 1 | 2 0 0 -1 1"},
  };
  static final int PIECE_BITS = 10;
  static final int PIECE_MASK = (1 << PIECE_BITS) - 1;
  private static final int MAX_TILES = 150000;
  private static final int MAX_NODES = 12000;

  private String spec = "";
  private int preset = 11;
  private int seed = 0;
  private int graph = 0;
  private int connected = 1;
  private int root = 0;
  private int range = 2;
  private int tries = 5000;
  private int set = -1;
  private int mode = MODE_FILL;
  private int level = 3;
  private double size = 2.0;
  private double rotate = 0.0;
  private double gap = 0.0;
  private double edges = 0.0;
  private int direct_color = DC_TYPE;
  private int dc_level = 1;
  private double dc_scale = 1.0;
  private double dc_offset = 0.0;
  private int dc_wrap = 0;
  private double dc_blend = 1.0;

  private String preset_reference = "org.jwildfire.create.tina.variation.reference.ReferenceFile ifstile-presets.pdf";

  // =============================================================================================
  // the family: everything that follows from the name alone

  static final class Family {
    String error;              // null when usable
    int nSets;
    int[][] pTarget;           // per set, per piece: target set
    int[][] pPower;            // per set, per piece: power of z
    int maxPow;
    long[] rev;                // the ring Z[g] = Z[x] / rev(x): rev monic, low -> high, length n + 1
    int n;                     // degree of the ring
    double zr, zi;             // the contraction z = 1 / W
    double k;                  // |z|
    double[] wr, wi;           // the basis g^j as complex numbers, j < n
    long[] wvec;               // the expansion W as a ring element
    long[][] wpow;             // W^j as ring elements, j <= 2 maxPow + 2
    String resolved;           // the name as it was understood, e.g. [a.6a2]C6[x^2-3x+3]
    long[][] units;            // rotations (roots of unity in the ring)
    double[] ur, ui;           // their complex values
    int[][] umul;              // unit product table
    int[] uinv;                // inverse unit
    int one;                   // index of the unit 1
    String key;
  }

  /** a tile of the family: the open choices filled in, plus everything derived from them */
  /** a tile: the maps in D dimensions (from a ring family or an AIFS file), plus everything derived from them */
  static final class Tile {
    String error;
    String name;               // IFStile name of the entry ($n) or of the family
    Family fam;                // ring tiles only
    int[][] pUnit;             // ring: per set, per piece: unit index
    long[][][] pT;             // ring: per set, per piece: translation (ring element)
    double[][] mr, mi, tr, ti; // ring: per set, per piece: x -> m x + t as complex numbers
    // generic part
    int D;                     // dimension of the drawing (1..3)
    int nSets;
    int[][] target;            // per set, per piece: target set
    double[][][] map;          // per set, per piece: D x D matrix (row-major) then translation
    double[][] weight;         // per set, per piece: |det|
    double[][] pieceScale;     // per set, per piece: |det|^(1/D)
    double[][] pieceCum;       // per set: cumulative piece weights for uniform sampling
    double[] area;             // measure of each set (right Perron vector)
    double[] left;             // left Perron vector (chaos game weights)
    double[][] cen;            // centroid of each set
    double[] rad;              // radius of each set around its centroid
    double dim;                // boundary dimension (NaN if unknown)
    int neighbours;            // neighbour count as IFStile prints it (-1 if unknown)
    boolean connected;         // every set is connected
    String graphNote;          // why there is no neighbour graph (diagnostics)
    // boundary graph (alive nodes only)
    int bn;
    int[] bSet;                // first set of the node
    int[][] bChild;            // children nodes
    int[][] bMap;              // map per child edge: (set << PIECE_BITS) | piece, or -1 for the identity
    double[][] bCum;           // cumulative edge weights per node
    int[][] bBySet;            // alive nodes per set
  }
  // =============================================================================================
  // cache: families and tiles are shared between instances and render threads

  private static final java.util.HashMap CACHE = new java.util.HashMap();

  static final class Search {
    Family fam;
    int range;
    long[][] basis;            // translation steps: unit * z^j, a basis of the lattice
    java.util.Random rnd;
    java.util.ArrayList found = new java.util.ArrayList();   // Tile, in discovery order
    java.util.HashSet seen = new java.util.HashSet();        // boundary dimensions found so far
    int imported;
    long tested;
    long lastFound;            // candidates tested when the last new tile came in
    boolean exhausted;         // nothing new for a long time: seeds wrap around
  }

  // =============================================================================================
  // per instance

  private transient Tile _t;
  private transient int _set, _D;
  private transient double[] _cen;
  private transient double _scale, _cosR, _sinR;
  // fill / map: the level-L subtiles of the shown set, as D-dimensional affine maps
  private transient int _nt;
  private transient double[][] _sub;
  private transient double[] _acum;
  private transient int[] _atype;
  private transient double[] _acol;
  // walkers: one interior point per set, one boundary point per boundary node
  private transient double[][] _w, _b;
  private transient double[] _tmp, _tmp2, _in;
  // iterate mode
  private transient int _cur;
  private transient double[][] _iterCum;
  private transient int[][] _iterSet, _iterPiece;

  @Override
  public void init(FlameTransformationContext pContext, Layer pLayer, XForm pXForm, double pAmount) {
    _t = null;
    Tile t = resolveTile();
    if (t == null || t.error != null) {
      if (t != null)
        System.err.println("ifs_tile: " + t.error);
      return;
    }
    _t = t;
    int D = t.D;
    _D = D;
    int s = set;
    if (s < 0 || s >= t.nSets) {
      // the set with the most pieces (IFStile shows that one)
      s = 0;
      for (int i = 1; i < t.nSets; i++)
        if (t.target[i].length >= t.target[s].length)
          s = i;
    }
    _set = s;
    _cen = (double[]) t.cen[s].clone();
    _scale = size / t.rad[s];
    double r = rotate * Math.PI / 180.0;
    _cosR = Math.cos(r);
    _sinR = Math.sin(r);
    _tmp = new double[3];
    _tmp2 = new double[3];
    _in = new double[3];

    // walkers
    java.util.Random rnd = new java.util.Random(12345);
    _w = new double[t.nSets][];
    for (int i = 0; i < t.nSets; i++)
      _w[i] = (double[]) t.cen[i].clone();
    for (int it = 0; it < 80; it++)
      stepInterior(rnd.nextDouble(), rnd.nextDouble());
    _b = new double[t.bn][];
    for (int b = 0; b < t.bn; b++)
      _b[b] = (double[]) t.cen[t.bSet[b]].clone();
    for (int sweep = 0; sweep < 80; sweep++)
      for (int b = 0; b < t.bn; b++)
        stepBoundary(b, rnd.nextDouble());

    // iterate mode: for every current set, the pieces that take its points (weights from the left Perron vector)
    _iterCum = new double[t.nSets][];
    _iterSet = new int[t.nSets][];
    _iterPiece = new int[t.nSets][];
    for (int c = 0; c < t.nSets; c++) {
      int cnt = 0;
      for (int i = 0; i < t.nSets; i++)
        for (int a = 0; a < t.target[i].length; a++)
          if (t.target[i][a] == c)
            cnt++;
      _iterCum[c] = new double[Math.max(1, cnt)];
      _iterSet[c] = new int[Math.max(1, cnt)];
      _iterPiece[c] = new int[Math.max(1, cnt)];
      int k = 0;
      double acc = 0.0;
      for (int i = 0; i < t.nSets; i++)
        for (int a = 0; a < t.target[i].length; a++)
          if (t.target[i][a] == c) {
            acc += t.weight[i][a] * t.left[i] + 1e-300;
            _iterCum[c][k] = acc;
            _iterSet[c][k] = i;
            _iterPiece[c][k] = a;
            k++;
          }
      if (cnt == 0) {
        // nothing takes points of this set: fall back to the pieces of the shown set
        _iterCum[c][0] = 1.0;
        _iterSet[c][0] = s;
        _iterPiece[c][0] = 0;
      }
    }
    _cur = s;

    buildSubtiles(t, s);
  }

  /** the tile for the current parameters: a built-in library entry, a pasted AIFS file, or an IFStile name */
  private Tile resolveTile() {
    if (preset > 0) {
      AFile lib = libraryFile(preset);
      if (lib == null) {
        Tile e = new Tile();
        e.error = "preset " + preset + " does not exist (1.." + (LIBRARY_NAMES.length) + ")";
        return e;
      }
      return aifsTile(lib, seed);
    }
    String sp = (spec == null) ? "" : spec;
    if (sp.trim().length() == 0)
      return aifsTile(libraryFile(11), seed);
    if (looksLikeAifs(sp))
      return aifsTile(parseAifsCached(sp), seed);
    int lib = libraryIndex(sp);
    if (lib > 0)
      return aifsTile(libraryFile(lib), seed);
    if (sp.indexOf("#tile") < 0 && sp.indexOf("<xform") < 0)
      sp = withBuiltInTiles(sp, root, graph);
    return getTile(sp, seed, root, range, tries, graph, connected != 0);
  }

  /** a spec that is just the name of a library file (or its polynomial, e.g. "x^2-3x+3"): its preset, else 0 */
  static int libraryIndex(String sp) {
    String t = sp.trim();
    if (t.indexOf('\n') >= 0 || t.indexOf('\r') >= 0)
      return 0;
    t = t.replaceAll("\\s+", "").toLowerCase();
    if (t.endsWith(".aifs"))
      t = t.substring(0, t.length() - 5);
    for (int k = 0; k < LIBRARY_NAMES.length; k++) {
      String n = LIBRARY_NAMES[k].replaceAll("\\s+", "").toLowerCase();
      if (n.equals(t) || (n.startsWith(t + "_") && t.indexOf('x') >= 0))
        return k + 1;
    }
    return 0;
  }

  /** the level-L subtiles of set s, weighted by area, with their colours for this instance */
  private void buildSubtiles(Tile t, int s) {
    int L = Math.max(0, level);
    while (L > 0 && countPaths(t, s, L) > MAX_TILES)
      L--;
    int cnt = (int) countPaths(t, s, L);
    _nt = cnt;
    _sub = new double[cnt][];
    _acum = new double[cnt];
    _atype = new int[cnt];
    _acol = new double[cnt];
    int[] path = new int[L + 1];
    int[] counter = new int[1];
    fillPaths(t, s, 0, L, identity(t.D), path, counter, 0.0, 0.0);
    double acc = 0.0;
    for (int i = 0; i < cnt; i++) {
      acc += _acum[i];
      _acum[i] = acc;
    }
    if (acc <= 0.0)
      for (int i = 0; i < cnt; i++)
        _acum[i] = i + 1;
  }

  private static long countPaths(Tile t, int s, int L) {
    long[] c = new long[t.nSets];
    for (int i = 0; i < t.nSets; i++)
      c[i] = 1;
    for (int l = 0; l < L; l++) {
      long[] nc = new long[t.nSets];
      for (int i = 0; i < t.nSets; i++)
        for (int a = 0; a < t.target[i].length; a++)
          nc[i] += c[t.target[i][a]];
      c = nc;
      if (c[s] > 10L * MAX_TILES)
        return c[s];
    }
    return c[s];
  }

  private void fillPaths(Tile t, int setIdx, int depth, int L, double[] comp, int[] path, int[] counter, double address, double addrW) {
    if (depth == L) {
      int idx = counter[0]++;
      _sub[idx] = comp;
      _atype[idx] = setIdx;
      _acum[idx] = Math.abs(detOf(t.D, comp)) * t.area[setIdx];
      _acol[idx] = subtileColour(t, setIdx, depth, comp, path, address);
      return;
    }
    int np = t.target[setIdx].length;
    for (int a = 0; a < np; a++) {
      path[depth] = a;
      double w = (depth == 0) ? 0.5 : addrW * 0.5;
      fillPaths(t, t.target[setIdx][a], depth + 1, L, compose(t.D, comp, t.map[setIdx][a]), path, counter, address + w * (a + 0.5) / np, w);
    }
  }

  private double subtileColour(Tile t, int type, int L, double[] comp, int[] path, double address) {
    int D = t.D;
    switch (direct_color) {
      case DC_TYPE:
        return (type + 0.5) / t.nSets;
      case DC_PIECE:
        return (L == 0) ? 0.5 : (path[0] + 0.5) / t.target[_set].length;
      case DC_ORIENT:
        return orientation(D, comp);
      case DC_RANDOM:
        return hash01(pathHash(path, L));
      case DC_SUPER:
        return hash01(pathHash(path, Math.max(0, L - dc_level)));
      case DC_CENTRE: {
        double[] c = new double[D];
        apply(D, comp, t.cen[type], c);
        double d = 0;
        for (int k = 0; k < D; k++)
          d += (c[k] - _cen[k]) * (c[k] - _cen[k]);
        return Math.sqrt(d) / t.rad[_set];
      }
      case DC_ADDRESS:
        return address;
      case DC_SIZE: {
        double sc = Math.pow(Math.abs(detOf(D, comp)) + 1e-300, 1.0 / D);
        double smin = 1.0;
        for (int i = 0; i < t.nSets; i++)
          for (int a = 0; a < t.target[i].length; a++)
            smin = Math.min(smin, Math.pow(Math.abs(detOf(D, t.map[i][a])) + 1e-300, 1.0 / D));
        if (smin >= 1.0 - 1e-9 || L == 0)
          return 0.5;
        return Math.log(sc) / Math.log(smin) / L;
      }
      default:
        return 0.0;
    }
  }

  /** rotation angle of a linear part (first column), shifted by half a turn for reflections, as 0..1 */
  private static double orientation(int D, double[] f) {
    if (D < 2)
      return (f[0] < 0) ? 0.75 : 0.25;
    double a = Math.atan2(f[D], f[0]) / (2.0 * Math.PI);
    if (detOf(D, f) < 0)
      a += 0.5;
    return a - Math.floor(a);
  }

  private static long pathHash(int[] path, int len) {
    long h = 0x9E3779B97F4A7C15L;
    for (int i = 0; i < len; i++)
      h = h * 0x100000001B3L + (path[i] + 1) * 0x632BE59BD9B4E019L;
    return h;
  }

  private static double hash01(long h) {
    h ^= (h >>> 33);
    h *= 0xff51afd7ed558ccdL;
    h ^= (h >>> 33);
    h *= 0xc4ceb9fe1a85ec53L;
    h ^= (h >>> 33);
    return ((h >>> 11) & 0xFFFFFFFFFFFFFL) / (double) 0x10000000000000L;
  }

  /** one sweep of the interior walkers: set i takes a random piece (area weighted) applied to its target's point */
  private void stepInterior(double u1, double u2) {
    Tile t = _t;
    int D = t.D;
    for (int i = 0; i < t.nSets; i++) {
      double u = (i == 0) ? u1 : hash01(Double.doubleToLongBits(u1 + i * 0.6180339887 + u2));
      double[] cum = t.pieceCum[i];
      double x = u * cum[cum.length - 1];
      int a = 0;
      while (a < cum.length - 1 && cum[a] < x)
        a++;
      apply(D, t.map[i][a], _w[t.target[i][a]], _tmp2);
      double[] wi = _w[i];
      for (int k = 0; k < D; k++)
        wi[k] = _tmp2[k];
    }
  }

  /** a point on the outline of a tile of the given set: a random descent through the boundary graph */
  private void sampleBoundary(int type, FlameTransformationContext ctx, double[] out) {
    Tile t = _t;
    int D = t.D;
    int[] list = t.bBySet[type];
    int b = list[(int) (ctx.random() * list.length) % list.length];
    int start = b;
    double[] comp = identity(D);
    double sc = 1.0;
    // descend until the composite has shrunk the stored point's uncertainty below a pixel
    for (int step = 0; step < 400 && sc > 3e-4; step++) {
      double[] cum = t.bCum[b];
      if (cum.length == 0)
        break;
      double u = ctx.random() * cum[cum.length - 1];
      int e = 0;
      while (e < cum.length - 1 && cum[e] < u)
        e++;
      int mp = t.bMap[b][e];
      if (mp >= 0) {
        int i = mp >> PIECE_BITS, a = mp & PIECE_MASK;
        comp = compose(D, comp, t.map[i][a]);
        sc *= t.pieceScale[i][a];
      }
      b = t.bChild[b][e];
    }
    apply(D, comp, _b[b], out);
    // keep the stored points fresh
    for (int k = 0; k < D; k++)
      _b[start][k] = out[k];
  }

  /** boundary node b takes a random child edge applied to the child's point */
  private void stepBoundary(int b, double u) {
    Tile t = _t;
    int[] ch = t.bChild[b];
    if (ch.length == 0)
      return;
    double[] cum = t.bCum[b];
    double uu = u * cum[cum.length - 1];
    int e = 0;
    while (e < cum.length - 1 && cum[e] < uu)
      e++;
    int c = ch[e], mp = t.bMap[b][e];
    if (mp >= 0) {
      int i = mp >> PIECE_BITS, a = mp & PIECE_MASK;
      apply(t.D, t.map[i][a], _b[c], _tmp2);
      for (int k = 0; k < t.D; k++)
        _b[b][k] = _tmp2[k];
    } else {
      for (int k = 0; k < t.D; k++)
        _b[b][k] = _b[c][k];
    }
  }

  @Override
  public void transform(FlameTransformationContext pContext, XForm pXForm, XYZPoint pAffineTP, XYZPoint pVarTP, double pAmount) {
    Tile t = _t;
    if (t == null)
      return;
    int D = _D;
    double col = pAffineTP.color;
    boolean onEdge = false;
    double[] p = _tmp;     // point in the frame of the tile (D coordinates)

    if (mode == MODE_ITERATE) {
      // the graph-directed IFS itself: the input is the point of the current set
      toTileFrame(pAffineTP, _in);
      double[] cum = _iterCum[_cur];
      double u = pContext.random() * cum[cum.length - 1];
      int k = 0;
      while (k < cum.length - 1 && cum[k] < u)
        k++;
      int i = _iterSet[_cur][k], a = _iterPiece[_cur][k];
      apply(D, t.map[i][a], _in, p);
      _cur = i;
      if (direct_color != DC_OFF) {
        switch (direct_color) {
          case DC_TYPE:
            col = (i + 0.5) / t.nSets;
            break;
          case DC_PIECE:
          case DC_ADDRESS:
            col = 0.5 * pAffineTP.color + 0.5 * (a + 0.5) / t.target[i].length;
            break;
          case DC_ORIENT:
            col = orientation(D, t.map[i][a]);
            break;
          case DC_SIZE:
            col = t.pieceScale[i][a];
            break;
          default:
            col = hash01(i * 1024 + a);
            break;
        }
      }
    } else {
      // fill: a uniform point of a random subtile; map: the input point carried into a random subtile
      double u = pContext.random() * _acum[_nt - 1];
      int lo = 0, hi = _nt - 1;
      while (lo < hi) {
        int mid = (lo + hi) >> 1;
        if (_acum[mid] < u)
          lo = mid + 1;
        else
          hi = mid;
      }
      int s = lo;
      int type = _atype[s];
      double[] loc = _tmp2;
      if (mode == MODE_FILL) {
        if (edges > 0.0 && pContext.random() < edges && t.bBySet != null && t.bBySet[type].length > 0) {
          sampleBoundary(type, pContext, loc);
          onEdge = true;
        } else {
          stepInterior(pContext.random(), pContext.random());
          for (int k = 0; k < D; k++)
            loc[k] = _w[type][k];
        }
      } else {
        // input in the normalised frame of the subtile's type
        double x = pAffineTP.x / size, y = pAffineTP.y / size, z = pAffineTP.z / size;
        double rx = _cosR * x + _sinR * y, ry = -_sinR * x + _cosR * y;
        double[] c = t.cen[type];
        double rr = t.rad[type];
        loc[0] = c[0] + rr * rx;
        if (D > 1)
          loc[1] = c[1] + rr * ry;
        if (D > 2)
          loc[2] = c[2] + rr * z;
      }
      if (gap != 0.0) {
        double[] c = t.cen[type];
        for (int k = 0; k < D; k++)
          loc[k] = c[k] + (1.0 - gap) * (loc[k] - c[k]);
      }
      if (direct_color == DC_RADIAL) {
        double d = 0;
        double[] c = t.cen[type];
        for (int k = 0; k < D; k++)
          d += (loc[k] - c[k]) * (loc[k] - c[k]);
        col = Math.sqrt(d) / t.rad[type];
      }
      apply(D, _sub[s], loc, p);
      if (direct_color != DC_OFF && direct_color != DC_RADIAL)
        col = (direct_color == DC_EDGE) ? (onEdge ? 1.0 : 0.0) : _acol[s];
    }

    // world
    double x = p[0] - _cen[0], y = (D > 1) ? p[1] - _cen[1] : 0.0;
    pVarTP.x += pAmount * (_cosR * x - _sinR * y) * _scale;
    pVarTP.y += pAmount * (_sinR * x + _cosR * y) * _scale;
    if (D > 2)
      pVarTP.z += pAmount * (p[2] - _cen[2]) * _scale;
    else if (pContext.isPreserveZCoordinate())
      pVarTP.z += pAmount * pAffineTP.z;

    if (direct_color != DC_OFF) {
      double c = col * dc_scale + dc_offset;
      boolean cyclic = direct_color == DC_RANDOM || direct_color == DC_SUPER || direct_color == DC_ORIENT;
      int wrap = (dc_wrap == 0) ? (cyclic ? 2 : 1) : dc_wrap;
      if (wrap == 2) {
        c = c - Math.floor(c);
      } else if (wrap == 3) {
        double q = (c * 0.5 - Math.floor(c * 0.5)) * 2.0;
        c = (q > 1.0) ? 2.0 - q : q;
      } else {
        c = (c < 0.0) ? 0.0 : (c > 1.0 ? 1.0 : c);
      }
      if (dc_blend != 1.0)
        c = Math.max(0.0, Math.min(1.0, pAffineTP.color + dc_blend * (c - pAffineTP.color)));
      pVarTP.color = c;
    }
  }

  /** flame coordinates back into the tile's own frame (inverse of the output mapping) */
  private void toTileFrame(XYZPoint pt, double[] out) {
    double x = pt.x / _scale, y = pt.y / _scale;
    out[0] = _cosR * x + _sinR * y + _cen[0];
    if (_D > 1)
      out[1] = -_sinR * x + _cosR * y + _cen[1];
    if (_D > 2)
      out[2] = pt.z / _scale + _cen[2];
  }

  // =============================================================================================
  // small affine algebra in D <= 3 dimensions: f = {matrix row-major (D*D), translation (D)}

  static double[] identity(int D) {
    double[] f = new double[D * D + D];
    for (int k = 0; k < D; k++)
      f[k * D + k] = 1.0;
    return f;
  }

  /** f o g */
  static double[] compose(int D, double[] f, double[] g) {
    double[] r = new double[D * D + D];
    for (int i = 0; i < D; i++) {
      for (int j = 0; j < D; j++) {
        double s = 0;
        for (int k = 0; k < D; k++)
          s += f[i * D + k] * g[k * D + j];
        r[i * D + j] = s;
      }
      double s = f[D * D + i];
      for (int k = 0; k < D; k++)
        s += f[i * D + k] * g[D * D + k];
      r[D * D + i] = s;
    }
    return r;
  }

  static void apply(int D, double[] f, double[] x, double[] out) {
    if (D == 2) {
      double a = f[0] * x[0] + f[1] * x[1] + f[4];
      double b = f[2] * x[0] + f[3] * x[1] + f[5];
      out[0] = a;
      out[1] = b;
      return;
    }
    double[] r = new double[D];
    for (int i = 0; i < D; i++) {
      double s = f[D * D + i];
      for (int k = 0; k < D; k++)
        s += f[i * D + k] * x[k];
      r[i] = s;
    }
    for (int i = 0; i < D; i++)
      out[i] = r[i];
  }

  static double detOf(int D, double[] f) {
    if (D == 1)
      return f[0];
    if (D == 2)
      return f[0] * f[3] - f[1] * f[2];
    return f[0] * (f[4] * f[8] - f[5] * f[7]) - f[1] * (f[3] * f[8] - f[5] * f[6]) + f[2] * (f[3] * f[7] - f[4] * f[6]);
  }

  // =============================================================================================
  // tile lookup: import (seed 0 with pasted xforms) or the seed-th distinct tile found by the search

  static Tile getTile(String spec, int seed, int root, int range, int tries, int graphIdx, boolean connectedOnly) {
    String name = firstName(spec);
    if (name == null) {
      Tile e = new Tile();
      e.error = "no IFStile name like [a2.b2-b.2a.b2]B4[x^4+x^2-2x+1] in the spec";
      return e;
    }
    Family fam;
    synchronized (CACHE) {
      String fkey = "F|" + name + "|" + root + "|" + graphIdx;
      Object o = CACHE.get(fkey);
      if (o == null) {
        o = buildFamily(name, root, graphIdx);
        CACHE.put(fkey, o);
      }
      fam = (Family) o;
    }
    if (fam.error != null) {
      Tile e = new Tile();
      e.error = fam.error;
      return e;
    }
    Search sr;
    synchronized (CACHE) {
      String skey = "S|" + spec + "|" + root + "|" + range + "|" + graphIdx + "|" + connectedOnly;
      Object o = CACHE.get(skey);
      if (o == null) {
        sr = new Search();
        sr.fam = fam;
        sr.range = range;
        sr.basis = latticeBasis(fam);
        sr.rnd = new java.util.Random(0x1F5711EL + range * 7919L);
        // pasted IFStile flames come first, in their order
        java.util.ArrayList blocks = new java.util.ArrayList();
        java.util.regex.Matcher fm = java.util.regex.Pattern.compile("<flame[\\s>].*?</flame>", java.util.regex.Pattern.DOTALL).matcher(spec);
        while (fm.find())
          blocks.add(fm.group());
        if (blocks.size() == 0 && spec.indexOf("<xform") >= 0)
          blocks.add(spec);
        // embedded exact tiles: lines "#tile u t0 t1 .. | u t0 .. | ..." (pieces in graph order)
        String[] lines = spec.split("[\\r\\n]+");
        for (int li = 0; li < lines.length; li++) {
          String l = lines[li].trim();
          if (!l.startsWith("#tile"))
            continue;
          Tile t = parseTileLine(fam, l.substring(5));
          if (t != null && finishTile(t, true) && sr.seen.add(String.valueOf(Math.round(t.dim * 1e6))))
            sr.found.add(t);
        }
        for (int b = 0; b < blocks.size(); b++) {
          Tile t = importTile(fam, (String) blocks.get(b));
          if (t.error != null) {
            System.err.println("ifs_tile: pasted flame " + (b + 1) + ": " + t.error);
            continue;
          }
          String dk = String.valueOf(Math.round(t.dim * 1e6));
          if (sr.seen.add(dk))
            sr.found.add(t);
        }
        sr.imported = sr.found.size();
        CACHE.put(skey, sr);
      } else
        sr = (Search) o;
    }
    synchronized (sr) {
      long budget = sr.tested + Math.max(100, tries);
      long deadline = System.currentTimeMillis() + 12000L;
      while (!sr.exhausted && sr.found.size() <= seed && sr.tested < budget && System.currentTimeMillis() < deadline) {
        // mostly: change one piece of a tile already found (the family is connected that way);
        // sometimes, and always while nothing is found yet: a fresh random candidate
        Tile cand;
        if (sr.found.size() > 0 && sr.rnd.nextDouble() < 0.9)
          cand = mutate((Tile) sr.found.get(sr.rnd.nextInt(sr.found.size())), sr.rnd, sr.basis, range);
        else
          cand = randomCandidate(fam, sr.rnd, sr.basis, range);
        sr.tested++;
        if (!finishTile(cand, false))
          continue;
        if (connectedOnly && !cand.connected)
          continue;
        String dk = String.valueOf(Math.round(cand.dim * 1e6));
        if (!sr.seen.add(dk))
          continue;
        finishTile(cand, true);
        sr.found.add(cand);
        sr.lastFound = sr.tested;
      }
      if (sr.found.size() > 0 && sr.tested - sr.lastFound > 25000L)
        sr.exhausted = true;
      if (sr.found.size() == 0) {
        Tile e = new Tile();
        e.error = "no tile found yet after " + sr.tested + " candidates; paste an IFStile flame of this family under the name, or raise tries";
        return e;
      }
      if (sr.exhausted)
        return (Tile) sr.found.get(seed % sr.found.size());
      if (sr.found.size() <= seed)
        System.err.println("ifs_tile: seed " + seed + " not reached yet (" + sr.found.size() + " tiles after " + sr.tested
            + " candidates); showing the last one found - the search continues on the next refresh");
      return (Tile) sr.found.get(Math.min(seed, sr.found.size() - 1));
    }
  }

  /** a typed family that is one of the presets (e.g. "x^3-2") gets the preset's checked tiles first */
  static String withBuiltInTiles(String spec, int root, int graphIdx) {
    String name = firstName(spec);
    if (name == null)
      return spec;
    Family f = cachedFamily(name, root, graphIdx);
    if (f.error != null)
      return spec;
    for (int p = 1; p < RING_TILES.length; p++) {
      Family g = cachedFamily(firstName(RING_TILES[p][1]), root, 0);
      if (g.error == null && f.resolved.equals(g.resolved))
        return RING_TILES[p][1];
    }
    return spec;
  }

  static Family cachedFamily(String name, int root, int graphIdx) {
    synchronized (CACHE) {
      String fkey = "F|" + name + "|" + root + "|" + graphIdx;
      Object o = CACHE.get(fkey);
      if (o == null) {
        o = buildFamily(name, root, graphIdx);
        CACHE.put(fkey, o);
      }
      return (Family) o;
    }
  }

  /** "u t0 .. t(n-1) | u t0 .. | ..." with the pieces in graph order */
  static Tile parseTileLine(Family f, String s) {
    try {
      String[] parts = s.trim().split("\\|");
      Tile t = new Tile();
      t.fam = f;
      t.pUnit = new int[f.nSets][];
      t.pT = new long[f.nSets][][];
      int k = 0;
      for (int i = 0; i < f.nSets; i++) {
        int np = f.pTarget[i].length;
        t.pUnit[i] = new int[np];
        t.pT[i] = new long[np][];
        for (int a = 0; a < np; a++) {
          String[] v = parts[k++].trim().split("\\s+");
          t.pUnit[i][a] = Integer.parseInt(v[0]);
          if (t.pUnit[i][a] < 0 || t.pUnit[i][a] >= f.units.length)
            return null;
          t.pT[i][a] = new long[f.n];
          for (int j = 0; j < f.n; j++)
            t.pT[i][a][j] = Long.parseLong(v[j + 1]);
        }
      }
      return t;
    } catch (Exception ex) {
      return null;
    }
  }

  static String tileLine(Tile t) {
    StringBuilder sb = new StringBuilder("#tile");
    Family f = t.fam;
    for (int i = 0; i < f.nSets; i++)
      for (int a = 0; a < f.pTarget[i].length; a++) {
        sb.append((i == 0 && a == 0) ? " " : " | ");
        sb.append(t.pUnit[i][a]);
        for (int j = 0; j < f.n; j++)
          sb.append(' ').append(t.pT[i][a][j]);
      }
    return sb.toString();
  }

  /** a basis of the lattice made of rotations times powers of W (then the plain basis), for small translation steps */
  static long[][] latticeBasis(Family f) {
    int n = f.n;
    java.util.ArrayList cands = new java.util.ArrayList();
    for (int b = 0; b < n && b < f.wpow.length; b++)
      for (int u = 0; u < f.units.length; u++)
        cands.add(mul(f, f.units[u], f.wpow[b]));
    for (int b = 0; b < n; b++) {
      long[] e = new long[n];
      e[b] = 1;
      cands.add(e);
    }
    long[][] B = new long[n][];
    double[][] M = new double[n][];
    int k = 0;
    for (int c = 0; c < cands.size() && k < n; c++) {
      long[] v = (long[]) cands.get(c);
      double[] dv = new double[n];
      for (int j = 0; j < n; j++)
        dv[j] = v[j];
      M[k] = dv;
      if (rank(M, k + 1) == k + 1) {
        B[k] = v;
        k++;
      }
    }
    if (k < n || Math.abs(Math.abs(det(M)) - 1.0) > 1e-6) {
      // fall back to the plain basis g^j
      for (int j = 0; j < n; j++) {
        B[j] = new long[n];
        B[j][j] = 1;
      }
    }
    return B;
  }

  private static int rank(double[][] A, int r) {
    int c = A[0].length;
    double[][] M = new double[r][];
    for (int i = 0; i < r; i++)
      M[i] = (double[]) A[i].clone();
    int rk = 0;
    for (int col = 0; col < c && rk < r; col++) {
      int p = -1;
      for (int i = rk; i < r; i++)
        if (Math.abs(M[i][col]) > 1e-9) {
          p = i;
          break;
        }
      if (p < 0)
        continue;
      double[] t = M[p];
      M[p] = M[rk];
      M[rk] = t;
      for (int i = 0; i < r; i++)
        if (i != rk) {
          double fct = M[i][col] / M[rk][col];
          for (int j = 0; j < c; j++)
            M[i][j] -= fct * M[rk][j];
        }
      rk++;
    }
    return rk;
  }

  private static double det(double[][] A) {
    int n = A.length;
    double[][] M = new double[n][];
    for (int i = 0; i < n; i++)
      M[i] = (double[]) A[i].clone();
    double d = 1;
    for (int c = 0; c < n; c++) {
      int p = c;
      for (int i = c; i < n; i++)
        if (Math.abs(M[i][c]) > Math.abs(M[p][c]))
          p = i;
      if (Math.abs(M[p][c]) < 1e-12)
        return 0;
      if (p != c) {
        double[] t = M[p];
        M[p] = M[c];
        M[c] = t;
        d = -d;
      }
      d *= M[c][c];
      for (int i = c + 1; i < n; i++) {
        double fct = M[i][c] / M[c][c];
        for (int j = c; j < n; j++)
          M[i][j] -= fct * M[c][j];
      }
    }
    return d;
  }

  /** a copy of t with one piece (sometimes two) given a new rotation and a shifted offset */
  static Tile mutate(Tile t, java.util.Random rnd, long[][] B, int range) {
    Family f = t.fam;
    Tile c = new Tile();
    c.fam = f;
    c.pUnit = new int[f.nSets][];
    c.pT = new long[f.nSets][][];
    for (int i = 0; i < f.nSets; i++) {
      c.pUnit[i] = (int[]) t.pUnit[i].clone();
      c.pT[i] = (long[][]) t.pT[i].clone();
    }
    int changes = (rnd.nextDouble() < 0.8) ? 1 : 2;
    for (int k = 0; k < changes; k++) {
      int i = rnd.nextInt(f.nSets);
      int a = rnd.nextInt(f.pTarget[i].length);
      c.pUnit[i][a] = rnd.nextInt(f.units.length);
      long[] v = (long[]) c.pT[i][a].clone();
      for (int b = 0; b < f.n; b++) {
        int s = rnd.nextInt(2 * range + 1) - range;
        for (int j = 0; j < f.n; j++)
          v[j] += s * B[b][j];
      }
      c.pT[i][a] = v;
    }
    return c;
  }

  /** the name: the first line of the spec that is not pasted XML or embedded tile data */
  static String firstName(String spec) {
    if (spec == null)
      return null;
    String[] lines = spec.split("[\\r\\n]+");
    for (int i = 0; i < lines.length; i++) {
      String l = lines[i].trim();
      if (l.length() == 0 || l.startsWith("<") || l.startsWith("#"))
        continue;
      if (l.indexOf('x') < 0 && l.indexOf('X') < 0)
        continue;
      return l.replaceAll("\\s+", "");
    }
    return null;
  }

  // =============================================================================================
  // family: parse the name, find z, the ring and its rotations

  private static final String RX_B = "\\[([^\\[\\]]*)\\]\\[([^\\[\\]]*[xX][^\\[\\]]*)\\]\\[?([A-Za-z]*)(\\d+)\\]?";
  private static final String RX_A = "\\[([^\\[\\]]*)\\]([A-Za-z]*)(\\d*)\\[([^\\[\\]]*[xX][^\\[\\]]*)\\]";
  private static final String RX_P = "\\[?([0-9xX+\\-^*]*[xX][0-9xX+\\-^*]*)\\]?([A-Za-z]*)(\\d*)";

  /**
   * Three ways of writing a family:
   *   [graph]B4[x^4+x^2-2x+1]   the polynomial of the expansion W (or of the contraction z = 1 / W)
   *   [graph][x+1][C12]         a polynomial in the rotation g = exp(2 pi i / 12): W = g + 1
   *   x^3-2                     the polynomial alone: the graph (one set) and the rotations are chosen
   */
  static Family buildFamily(String name, int rootIdx, int graphIdx) {
    Family f = new Family();
    f.key = name;
    try {
      String s = name.replaceAll("\\s+", "").replace('X', 'x');
      String graph = null, poly = null;
      int groupN = 0;
      boolean cyclo = false;
      java.util.regex.Matcher m;
      if ((m = java.util.regex.Pattern.compile(RX_B).matcher(s)).matches()) {
        graph = m.group(1);
        poly = m.group(2);
        groupN = Integer.parseInt(m.group(4));
        cyclo = true;
      } else if ((m = java.util.regex.Pattern.compile(RX_A).matcher(s)).matches()) {
        graph = m.group(1);
        groupN = (m.group(3).length() > 0) ? Integer.parseInt(m.group(3)) : 0;
        poly = m.group(4);
      } else if ((m = java.util.regex.Pattern.compile(RX_P).matcher(s)).matches()) {
        poly = m.group(1);
        groupN = (m.group(3).length() > 0) ? Integer.parseInt(m.group(3)) : 0;
      } else {
        f.error = "cannot read '" + name + "' - write it like [a2.b2-b.2a.b2]B4[x^4+x^2-2x+1], [3a.b-2a.b][x+1][C12] or x^3-2";
        return f;
      }
      if (graph != null && !parseGraph(f, graph))
        return f;
      long[] P = parsePoly(poly);
      if (P.length < 2) {
        f.error = "the polynomial needs an x";
        return f;
      }
      // ---- candidate rings: (ring polynomial R, generator g as complex, W as ring element, W as complex)
      java.util.ArrayList cands = new java.util.ArrayList();   // Object[]{long[] R, double[] g, long[] Wvec, double[] W}
      if (cyclo) {
        if (groupN < 3) {
          f.error = "the rotation group needs order 3 or more (C3, C4, C6, C12 ...)";
          return f;
        }
        long[] R = cyclotomic(groupN);
        for (int k = 1; k < groupN; k++) {
          if (gcd(k, groupN) != 1)
            continue;
          double a = 2.0 * Math.PI * k / groupN;
          double[] g = {Math.cos(a), Math.sin(a)};
          // W = P(g): Horner in the ring and in the complex numbers
          Family tmp = new Family();
          tmp.n = R.length - 1;
          tmp.rev = R;
          long[] gv = new long[tmp.n];
          gv[1] = 1;
          long[] wv = new long[tmp.n];
          double wr = 0, wi = 0;
          for (int j = P.length - 1; j >= 0; j--) {
            wv = mul(tmp, wv, gv);
            wv[0] += P[j];
            double t = wr * g[0] - wi * g[1] + P[j];
            wi = wr * g[1] + wi * g[0];
            wr = t;
          }
          if (wr * wr + wi * wi > 1.0 + 1e-9)
            cands.add(new Object[]{R, g, wv, new double[]{wr, wi}});
        }
      } else {
        int deg = P.length - 1;
        double[][] rts = roots(P);
        // contracting roots z (the ring of W = 1 / z is the reversed polynomial), then expanding roots W
        for (int pass = 0; pass < 2; pass++) {
          java.util.ArrayList list = new java.util.ArrayList();
          for (int r = 0; r < rts.length; r++) {
            double re = rts[r][0], im = rts[r][1], ab = Math.sqrt(re * re + im * im);
            if (Math.abs(im) < 1e-9 || im < 0)
              continue;
            if (pass == 0 && ab < 1.0 - 1e-9 && Math.abs(P[0]) == 1)
              list.add(new double[]{re / (ab * ab), -im / (ab * ab)});    // W = 1 / z
            if (pass == 1 && ab > 1.0 + 1e-9 && Math.abs(P[deg]) == 1)
              list.add(new double[]{re, im});
          }
          long[] R = new long[deg + 1];
          for (int j = 0; j <= deg; j++)
            R[j] = (pass == 0) ? P[deg - j] * P[0] : P[j] * P[deg];
          for (int q = 0; q < list.size(); q++) {
            double[] W = (double[]) list.get(q);
            long[] wv = new long[deg];
            wv[1] = 1;
            cands.add(new Object[]{R, W, wv, W});
          }
        }
        if (cands.size() == 0) {
          f.error = "the polynomial has no complex root that fits: it needs leading coefficient +-1 (or constant +-1) and a non-real root";
          return f;
        }
      }
      // ---- keep the candidates whose |z| fits the graph (or allows a graph, when none is given)
      java.util.ArrayList ok = new java.util.ArrayList();
      for (int c = 0; c < cands.size(); c++) {
        double[] W = (double[]) ((Object[]) cands.get(c))[3];
        double k = 1.0 / Math.sqrt(W[0] * W[0] + W[1] * W[1]);
        if (graph != null) {
          if (Math.abs(spectralRadius(f, k) - 1.0) < 1e-6)
            ok.add(cands.get(c));
        } else if (autoGraphs(k * k).size() > 0)
          ok.add(cands.get(c));
      }
      if (ok.size() == 0) {
        f.error = (graph != null) ? "no root of the polynomial gives a contraction that satisfies the area equation of the graph"
            : "no single-set graph fits this polynomial; give a graph, e.g. [a.a]C4[x^2-2x+2]";
        return f;
      }
      Object[] cand = (Object[]) ok.get(((rootIdx % ok.size()) + ok.size()) % ok.size());
      long[] R = (long[]) cand[0];
      double[] g = (double[]) cand[1];
      f.wvec = (long[]) cand[2];
      double[] W = (double[]) cand[3];
      int n = R.length - 1;
      if (n < 2 || n > 10) {
        f.error = "the number ring has degree " + n + " (2..10 supported)";
        return f;
      }
      f.n = n;
      f.rev = R;
      double d = W[0] * W[0] + W[1] * W[1];
      f.zr = W[0] / d;
      f.zi = -W[1] / d;
      f.k = Math.sqrt(f.zr * f.zr + f.zi * f.zi);
      if (graph == null) {
        java.util.ArrayList gs = autoGraphs(f.k * f.k);
        graph = (String) gs.get(((graphIdx % gs.size()) + gs.size()) % gs.size());
        if (!parseGraph(f, graph))
          return f;
      }
      f.wr = new double[n];
      f.wi = new double[n];
      f.wr[0] = 1.0;
      for (int j = 1; j < n; j++) {
        f.wr[j] = f.wr[j - 1] * g[0] - f.wi[j - 1] * g[1];
        f.wi[j] = f.wr[j - 1] * g[1] + f.wi[j - 1] * g[0];
      }
      int kmax = 2 * f.maxPow + 2;
      f.wpow = new long[kmax + 1][];
      f.wpow[0] = new long[n];
      f.wpow[0][0] = 1;
      for (int j = 1; j <= kmax; j++)
        f.wpow[j] = mul(f, f.wpow[j - 1], f.wvec);
      // ---- rotations
      java.util.ArrayList us = new java.util.ArrayList();
      long[] onev = f.wpow[0];
      if (cyclo) {
        long[] gv = new long[n];
        gv[1] = 1;
        long[] p = (long[]) onev.clone();
        int order = (groupN % 2 == 1) ? 2 * groupN : groupN;
        for (int j = 0; j < groupN; j++) {
          us.add(p);
          if (groupN % 2 == 1) {
            long[] q = new long[n];
            for (int i = 0; i < n; i++)
              q[i] = -p[i];
            us.add(q);
          }
          p = mul(f, p, gv);
        }
      } else {
        // the roots of unity of the ring form a cyclic group: find its generator exp(2 pi i / m), largest m first
        int maxOrder = (groupN > 0) ? groupN : 24;
        for (int mo = maxOrder; mo >= 1; mo--) {
          if (groupN > 0 && groupN % mo != 0)
            continue;
          double a = 2.0 * Math.PI / mo;
          long[] gen = latticePoint(f, Math.cos(a), Math.sin(a));
          if (gen == null)
            continue;
          long[] p = (long[]) gen.clone();
          boolean okGen = false;
          for (int e = 1; e <= mo; e++) {
            if (java.util.Arrays.equals(p, onev)) {
              okGen = (e == mo);
              break;
            }
            p = mul(f, p, gen);
          }
          if (!okGen)
            continue;
          p = (long[]) onev.clone();
          for (int e = 0; e < mo; e++) {
            us.add(p);
            p = mul(f, p, gen);
          }
          break;
        }
      }
      int nu = us.size();
      f.units = new long[nu][];
      f.ur = new double[nu];
      f.ui = new double[nu];
      double[] ang = new double[nu];
      for (int q = 0; q < nu; q++) {
        long[] u = (long[]) us.get(q);
        double a = Math.atan2(projI(f, u), projR(f, u));
        ang[q] = (a < -1e-9) ? a + 2 * Math.PI : Math.max(0.0, a);
      }
      for (int q = 0; q < nu; q++) {
        int best = -1;
        for (int r = 0; r < nu; r++)
          if (us.get(r) != null && (best < 0 || ang[r] < ang[best]))
            best = r;
        f.units[q] = (long[]) us.get(best);
        us.set(best, null);
        f.ur[q] = projR(f, f.units[q]);
        f.ui[q] = projI(f, f.units[q]);
      }
      f.umul = new int[nu][nu];
      f.uinv = new int[nu];
      for (int a = 0; a < nu; a++) {
        if (java.util.Arrays.equals(f.units[a], onev))
          f.one = a;
        for (int b = 0; b < nu; b++) {
          long[] p = mul(f, f.units[a], f.units[b]);
          for (int c = 0; c < nu; c++)
            if (java.util.Arrays.equals(p, f.units[c]))
              f.umul[a][b] = c;
        }
      }
      for (int a = 0; a < nu; a++)
        for (int b = 0; b < nu; b++)
          if (f.umul[a][b] == f.one)
            f.uinv[a] = b;
      f.resolved = "[" + graph + "]" + (cyclo ? "" : ("C" + nu)) + "[" + poly + "]" + (cyclo ? "[C" + groupN + "]" : "");
    } catch (Exception ex) {
      f.error = "cannot read " + name + ": " + ex;
    }
    return f;
  }

  private static boolean parseGraph(Family f, String graph) {
    String[] parts = graph.split("-");
    f.nSets = parts.length;
    f.pTarget = new int[f.nSets][];
    f.pPower = new int[f.nSets][];
    f.maxPow = 1;
    for (int i = 0; i < f.nSets; i++) {
      java.util.ArrayList tg = new java.util.ArrayList(), pw = new java.util.ArrayList();
      String[] toks = parts[i].split("\\.");
      for (int q = 0; q < toks.length; q++) {
        java.util.regex.Matcher tm = java.util.regex.Pattern.compile("(\\d*)([A-Za-z])(\\d*)").matcher(toks[q].trim());
        if (!tm.matches()) {
          f.error = "cannot read piece '" + toks[q] + "' of the graph";
          return false;
        }
        int mult = (tm.group(1).length() > 0) ? Integer.parseInt(tm.group(1)) : 1;
        int target = Character.toLowerCase(tm.group(2).charAt(0)) - 'a';
        int power = (tm.group(3).length() > 0) ? Integer.parseInt(tm.group(3)) : 1;
        if (target < 0 || target >= f.nSets) {
          f.error = "piece '" + toks[q] + "' refers to a set that is not defined";
          return false;
        }
        for (int r = 0; r < mult; r++) {
          tg.add(Integer.valueOf(target));
          pw.add(Integer.valueOf(power));
        }
        f.maxPow = Math.max(f.maxPow, power);
      }
      if (tg.size() > 63 || tg.size() < 1) {
        f.error = "each set needs 1..63 pieces";
        return false;
      }
      f.pTarget[i] = new int[tg.size()];
      f.pPower[i] = new int[tg.size()];
      for (int q = 0; q < tg.size(); q++) {
        f.pTarget[i][q] = ((Integer) tg.get(q)).intValue();
        f.pPower[i][q] = ((Integer) pw.get(q)).intValue();
      }
    }
    return true;
  }

  /**
   * graphs that satisfy the area equation for q = |z|^2: one set (sum c_p q^p = 1, up to 16 pieces), then two sets
   * (entries with up to 4 pieces of powers 1..3 each, Perron root 1); fewest pieces first
   */
  static java.util.ArrayList autoGraphs(double q) {
    java.util.ArrayList out = new java.util.ArrayList();
    java.util.ArrayList cost = new java.util.ArrayList();
    int[] c = new int[7];
    autoRec(q, 1, 0.0, 0, c, out, cost);
    // two sets: entries M[i][j] = sum_p e[p] q^p
    java.util.ArrayList ents = new java.util.ArrayList();
    for (int c1 = 0; c1 <= 4; c1++)
      for (int c2 = 0; c1 + c2 <= 4; c2++)
        for (int c3 = 0; c1 + c2 + c3 <= 4; c3++)
          ents.add(new int[]{0, c1, c2, c3});
    int ne = ents.size();
    double[] val = new double[ne];
    int[] pcs = new int[ne];
    for (int e = 0; e < ne; e++) {
      int[] x = (int[]) ents.get(e);
      val[e] = x[1] * q + x[2] * q * q + x[3] * q * q * q;
      pcs[e] = x[1] + x[2] + x[3];
    }
    java.util.HashSet seen = new java.util.HashSet();
    for (int a00 = 0; a00 < ne; a00++) {
      if (val[a00] >= 1.0 - 1e-9)
        continue;
      for (int a11 = 0; a11 < ne; a11++) {
        if (val[a11] >= 1.0 - 1e-9)
          continue;
        double need = (1.0 - val[a00]) * (1.0 - val[a11]);
        for (int a01 = 1; a01 < ne; a01++) {
          if (val[a01] <= 0)
            continue;
          double v10 = need / val[a01];
          for (int a10 = 1; a10 < ne; a10++) {
            if (Math.abs(val[a10] - v10) > 1e-9)
              continue;
            int p0 = pcs[a00] + pcs[a01], p1 = pcs[a10] + pcs[a11];
            if (p0 < 1 || p1 < 1 || p0 + p1 < 3)
              continue;
            String g = graphSet((int[]) ents.get(a00), (int[]) ents.get(a01)) + "-" + graphSet((int[]) ents.get(a10), (int[]) ents.get(a11));
            if (seen.add(g)) {
              out.add(g);
              cost.add(Integer.valueOf(1000 + (p0 + p1) * 16));
            }
          }
        }
      }
    }
    // sort by cost (stable)
    int n = out.size();
    for (int i = 1; i < n; i++)
      for (int j = i; j > 0 && ((Integer) cost.get(j)).intValue() < ((Integer) cost.get(j - 1)).intValue(); j--) {
        Object t = out.get(j);
        out.set(j, out.get(j - 1));
        out.set(j - 1, t);
        t = cost.get(j);
        cost.set(j, cost.get(j - 1));
        cost.set(j - 1, t);
      }
    while (out.size() > 60)
      out.remove(out.size() - 1);
    return out;
  }

  /** "2a.b2" style text of one set: copies of a (counts per power) then of b */
  private static String graphSet(int[] toA, int[] toB) {
    StringBuilder sb = new StringBuilder();
    for (int t = 0; t < 2; t++) {
      int[] e = (t == 0) ? toA : toB;
      for (int p = 1; p < e.length; p++)
        if (e[p] > 0) {
          if (sb.length() > 0)
            sb.append('.');
          if (e[p] > 1)
            sb.append(e[p]);
          sb.append((char) ('a' + t));
          if (p > 1)
            sb.append(p);
        }
    }
    return sb.toString();
  }

  private static void autoRec(double q, int p, double sum, int pieces, int[] c, java.util.ArrayList out, java.util.ArrayList cost) {
    if (Math.abs(sum - 1.0) < 1e-9 && pieces >= 2) {
      StringBuilder gb = new StringBuilder();
      int maxp = 0;
      for (int k = 1; k < c.length; k++)
        if (c[k] > 0) {
          if (gb.length() > 0)
            gb.append('.');
          if (c[k] > 1)
            gb.append(c[k]);
          gb.append('a');
          if (k > 1)
            gb.append(k);
          maxp = k;
        }
      out.add(gb.toString());
      cost.add(Integer.valueOf(pieces * 16 + maxp));
      return;
    }
    if (p > 6 || sum > 1.0 + 1e-9 || out.size() > 40)
      return;
    double qp = Math.pow(q, p);
    for (int k = 0; pieces + k <= 16 && sum + k * qp <= 1.0 + 1e-9; k++) {
      c[p] = k;
      autoRec(q, p + 1, sum + k * qp, pieces + k, c, out, cost);
    }
    c[p] = 0;
  }

  static long[] cyclotomic(int n) {
    // x^n - 1 divided by the cyclotomic polynomials of the proper divisors
    long[] p = new long[n + 1];
    p[0] = -1;
    p[n] = 1;
    for (int d = 1; d < n; d++) {
      if (n % d != 0)
        continue;
      long[] q = cyclotomic(d);
      p = divide(p, q);
    }
    return p;
  }

  private static long[] divide(long[] a, long[] b) {
    // exact division of integer polynomials, b monic; low -> high
    int da = a.length - 1, db = b.length - 1;
    long[] r = (long[]) a.clone();
    long[] q = new long[da - db + 1];
    for (int k = da - db; k >= 0; k--) {
      long c = r[k + db];
      q[k] = c;
      for (int j = 0; j <= db; j++)
        r[k + j] -= c * b[j];
    }
    return q;
  }

  private static int gcd(int a, int b) {
    while (b != 0) {
      int t = a % b;
      a = b;
      b = t;
    }
    return Math.abs(a);
  }

  private static long maxAbs(long[] v) {
    long m = 0;
    for (int i = 0; i < v.length; i++)
      m = Math.max(m, Math.abs(v[i]));
    return m;
  }

  /** spectral radius of the area matrix sum |z|^(2 power) */
  private static double spectralRadius(Family f, double k) {
    int m = f.nSets;
    double[][] M = new double[m][m];
    for (int i = 0; i < m; i++)
      for (int a = 0; a < f.pTarget[i].length; a++)
        M[i][f.pTarget[i][a]] += Math.pow(k, 2.0 * f.pPower[i][a]);
    double[] v = new double[m];
    for (int i = 0; i < m; i++)
      v[i] = 1.0;
    double lam = 0.0;
    for (int it = 0; it < 2000; it++) {
      double[] nv = new double[m];
      double s = 0;
      for (int i = 0; i < m; i++) {
        for (int j = 0; j < m; j++)
          nv[i] += (M[i][j] + (i == j ? 1.0 : 0.0)) * v[j];
        s = Math.max(s, nv[i]);
      }
      for (int i = 0; i < m; i++)
        nv[i] /= s;
      lam = s - 1.0;
      v = nv;
    }
    return lam;
  }

  /** polynomial with integer coefficients, low -> high */
  static long[] parsePoly(String s) {
    s = s.replaceAll("\\s+", "").replace("**", "^").replace("*", "");
    java.util.regex.Matcher m = java.util.regex.Pattern.compile("([+-]?)(\\d*)(x?)(?:\\^(\\d+))?").matcher(s);
    java.util.HashMap c = new java.util.HashMap();
    int maxDeg = 0;
    while (m.find()) {
      if (m.group().length() == 0)
        continue;
      if (m.group(2).length() == 0 && m.group(3).length() == 0)
        continue;
      long v = (m.group(2).length() > 0) ? Long.parseLong(m.group(2)) : 1L;
      if ("-".equals(m.group(1)))
        v = -v;
      int deg = (m.group(3).length() > 0) ? ((m.group(4) != null) ? Integer.parseInt(m.group(4)) : 1) : 0;
      Integer key = Integer.valueOf(deg);
      Long old = (Long) c.get(key);
      c.put(key, Long.valueOf(v + ((old == null) ? 0L : old.longValue())));
      maxDeg = Math.max(maxDeg, deg);
    }
    long[] r = new long[maxDeg + 1];
    java.util.Iterator it = c.keySet().iterator();
    while (it.hasNext()) {
      Integer key = (Integer) it.next();
      r[key.intValue()] = ((Long) c.get(key)).longValue();
    }
    return r;
  }

  /** all complex roots (Durand-Kerner), as {re, im} */
  static double[][] roots(long[] p) {
    int n = p.length - 1;
    double lead = p[n];
    double[] cr = new double[n + 1];
    for (int i = 0; i <= n; i++)
      cr[i] = p[i] / lead;
    double[] xr = new double[n], xi = new double[n];
    for (int i = 0; i < n; i++) {
      double a = 2 * Math.PI * i / n + 0.4;
      xr[i] = 0.9 * Math.cos(a);
      xi[i] = 0.9 * Math.sin(a);
    }
    for (int it = 0; it < 2000; it++) {
      double delta = 0;
      for (int i = 0; i < n; i++) {
        // p(x)
        double vr = 1, vi = 0;
        for (int j = n - 1; j >= 0; j--) {
          double t = vr * xr[i] - vi * xi[i] + cr[j];
          vi = vr * xi[i] + vi * xr[i];
          vr = t;
        }
        double dr = 1, di = 0;
        for (int j = 0; j < n; j++) {
          if (j == i)
            continue;
          double ar = xr[i] - xr[j], ai = xi[i] - xi[j];
          double t = dr * ar - di * ai;
          di = dr * ai + di * ar;
          dr = t;
        }
        double den = dr * dr + di * di;
        if (den == 0)
          den = 1e-300;
        double qr = (vr * dr + vi * di) / den, qi = (vi * dr - vr * di) / den;
        xr[i] -= qr;
        xi[i] -= qi;
        delta = Math.max(delta, Math.abs(qr) + Math.abs(qi));
      }
      if (delta < 1e-15)
        break;
    }
    // polish with Newton on the full polynomial
    double[][] r = new double[n][];
    for (int i = 0; i < n; i++) {
      double x = xr[i], y = xi[i];
      for (int it = 0; it < 20; it++) {
        double vr = 1, vi = 0, dr = 0, di = 0;
        for (int j = n - 1; j >= 0; j--) {
          double t = dr * x - di * y + vr;
          di = dr * y + di * x + vi;
          dr = t;
          t = vr * x - vi * y + cr[j];
          vi = vr * y + vi * x;
          vr = t;
        }
        double den = dr * dr + di * di;
        if (den == 0)
          break;
        x -= (vr * dr + vi * di) / den;
        y -= (vi * dr - vr * di) / den;
      }
      r[i] = new double[]{x, y};
    }
    return r;
  }

  /** product in Z[w] = Z[x] / rev(x) */
  static long[] mul(Family f, long[] u, long[] v) {
    int n = f.n;
    long[] t = new long[2 * n - 1];
    for (int i = 0; i < n; i++) {
      if (u[i] == 0)
        continue;
      for (int j = 0; j < n; j++)
        t[i + j] += u[i] * v[j];
    }
    for (int k = 2 * n - 2; k >= n; k--) {
      long c = t[k];
      if (c == 0)
        continue;
      t[k] = 0;
      for (int j = 0; j < n; j++)
        t[k - n + j] -= c * f.rev[j];
    }
    long[] r = new long[n];
    for (int i = 0; i < n; i++)
      r[i] = t[i];
    return r;
  }

  private static double projR(Family f, long[] v) {
    double s = 0;
    for (int j = 0; j < f.n; j++)
      s += v[j] * f.wr[j];
    return s;
  }

  private static double projI(Family f, long[] v) {
    double s = 0;
    for (int j = 0; j < f.n; j++)
      s += v[j] * f.wi[j];
    return s;
  }

  // =============================================================================================
  // candidates

  static Tile randomCandidate(Family f, java.util.Random rnd, long[][] B, int range) {
    Tile t = new Tile();
    t.fam = f;
    t.pUnit = new int[f.nSets][];
    t.pT = new long[f.nSets][][];
    for (int i = 0; i < f.nSets; i++) {
      int np = f.pTarget[i].length;
      t.pUnit[i] = new int[np];
      t.pT[i] = new long[np][];
      for (int a = 0; a < np; a++) {
        t.pUnit[i][a] = rnd.nextInt(f.units.length);
        long[] v = new long[f.n];
        if (a > 0)
          for (int b = 0; b < f.n; b++) {
            int s = rnd.nextInt(2 * range + 1) - range;
            for (int j = 0; j < f.n; j++)
              v[j] += s * B[b][j];
          }
        t.pT[i][a] = v;
      }
    }
    return t;
  }

  /** an exact tile from pasted IFStile xforms (coefs + chaos) */
  static Tile importTile(Family f, String text) {
    Tile e = new Tile();
    try {
      java.util.ArrayList xs = new java.util.ArrayList();
      java.util.regex.Matcher xm = java.util.regex.Pattern.compile("<xform[^>]*>").matcher(text);
      while (xm.find()) {
        String tag = xm.group();
        java.util.regex.Matcher cm = java.util.regex.Pattern.compile("coefs\\s*=\\s*\"([^\"]+)\"").matcher(tag);
        java.util.regex.Matcher hm = java.util.regex.Pattern.compile("chaos\\s*=\\s*\"([^\"]+)\"").matcher(tag);
        if (!cm.find())
          continue;
        String[] cs = cm.group(1).trim().split("\\s+");
        if (cs.length < 6) {
          e.error = "an <xform> has fewer than 6 coefs";
          return e;
        }
        double[] c = new double[6];
        for (int q = 0; q < 6; q++)
          c[q] = Double.parseDouble(cs[q]);
        String chaos = hm.find() ? hm.group(1).trim() : "";
        xs.add(new Object[]{c, chaos});
      }
      int nx = xs.size();
      if (nx == 0) {
        e.error = "no <xform> in the pasted text";
        return e;
      }
      // sets = distinct chaos rows; target of y = the set of an x after which y may follow
      java.util.ArrayList rows = new java.util.ArrayList();
      int[] setOf = new int[nx];
      int[][] allowed = new int[nx][];
      for (int x = 0; x < nx; x++) {
        String ch = (String) ((Object[]) xs.get(x))[1];
        int idx = rows.indexOf(ch);
        if (idx < 0) {
          rows.add(ch);
          idx = rows.size() - 1;
        }
        setOf[x] = idx;
        String[] p = (ch.length() > 0) ? ch.split("\\s+") : new String[0];
        allowed[x] = new int[nx];
        for (int y = 0; y < nx; y++)
          allowed[x][y] = (p.length == 0) ? 1 : ((y < p.length && Double.parseDouble(p[y]) != 0.0) ? 1 : 0);
      }
      int ns = rows.size();
      if (ns != f.nSets) {
        e.error = "the pasted flame has " + ns + " sets, the name " + f.nSets;
        return e;
      }
      int[] targetOf = new int[nx];
      for (int y = 0; y < nx; y++) {
        targetOf[y] = -1;
        for (int x = 0; x < nx; x++)
          if (allowed[x][y] == 1) {
            targetOf[y] = setOf[x];
            break;
          }
      }
      // exact pieces
      int[] pw = new int[nx], un = new int[nx];
      long[][] tv = new long[nx][];
      for (int x = 0; x < nx; x++) {
        double[] c = (double[]) ((Object[]) xs.get(x))[0];
        double mr = c[0], mi = c[1];
        double ab = Math.sqrt(mr * mr + mi * mi);
        int p = (int) Math.round(Math.log(ab) / Math.log(f.k));
        pw[x] = p;
        // m / z^p
        double qr = 1, qi = 0;
        for (int j = 0; j < p; j++) {
          double tq = qr * f.zr - qi * f.zi;
          qi = qr * f.zi + qi * f.zr;
          qr = tq;
        }
        double den = qr * qr + qi * qi;
        double ur = (mr * qr + mi * qi) / den, ui = (mi * qr - mr * qi) / den;
        int best = 0;
        for (int u = 1; u < f.units.length; u++)
          if (Math.hypot(f.ur[u] - ur, f.ui[u] - ui) < Math.hypot(f.ur[best] - ur, f.ui[best] - ui))
            best = u;
        if (Math.hypot(f.ur[best] - ur, f.ui[best] - ui) > 1e-6 || Math.abs(c[2] - (-c[1])) > 1e-6 || Math.abs(c[3] - c[0]) > 1e-6) {
          e.error = "xform " + (x + 1) + " is not z^p times a rotation of this family";
          return e;
        }
        un[x] = best;
        tv[x] = latticePoint(f, c[4], c[5]);
        if (tv[x] == null) {
          e.error = "the offset of xform " + (x + 1) + " is not a small point of the lattice";
          return e;
        }
      }
      // match the pasted sets with the name's sets
      int[] perm = new int[ns];
      if (!matchSets(f, ns, nx, setOf, targetOf, pw, perm, 0, new boolean[ns])) {
        e.error = "the pasted flame does not fit the graph of the name";
        return e;
      }
      Tile t = new Tile();
      t.fam = f;
      t.pUnit = new int[ns][];
      t.pT = new long[ns][][];
      for (int i = 0; i < ns; i++) {
        int np = f.pTarget[i].length;
        t.pUnit[i] = new int[np];
        t.pT[i] = new long[np][];
        boolean[] used = new boolean[nx];
        for (int a = 0; a < np; a++) {
          for (int x = 0; x < nx; x++) {
            if (!used[x] && perm[setOf[x]] == i && perm[targetOf[x]] == f.pTarget[i][a] && pw[x] == f.pPower[i][a]) {
              used[x] = true;
              t.pUnit[i][a] = un[x];
              t.pT[i][a] = tv[x];
              break;
            }
          }
        }
      }
      if (!finishTile(t, true)) {
        if (t.error == null)
          t.error = "the pasted maps do not make a tile";
      }
      return t;
    } catch (Exception ex) {
      e.error = "cannot import: " + ex;
      return e;
    }
  }

  private static boolean matchSets(Family f, int ns, int nx, int[] setOf, int[] targetOf, int[] pw, int[] perm, int k, boolean[] used) {
    if (k == ns) {
      for (int i = 0; i < ns; i++) {
        // multiset of (target, power) of the pasted set mapped to i equals the name's
        int np = f.pTarget[i].length;
        int cnt = 0;
        for (int x = 0; x < nx; x++)
          if (perm[setOf[x]] == i)
            cnt++;
        if (cnt != np)
          return false;
        boolean[] u = new boolean[nx];
        for (int a = 0; a < np; a++) {
          boolean hit = false;
          for (int x = 0; x < nx && !hit; x++)
            if (!u[x] && perm[setOf[x]] == i && perm[targetOf[x]] == f.pTarget[i][a] && pw[x] == f.pPower[i][a]) {
              u[x] = true;
              hit = true;
            }
          if (!hit)
            return false;
        }
      }
      return true;
    }
    for (int i = 0; i < ns; i++) {
      if (used[i])
        continue;
      used[i] = true;
      perm[k] = i;
      if (matchSets(f, ns, nx, setOf, targetOf, pw, perm, k + 1, used))
        return true;
      used[i] = false;
    }
    return false;
  }

  /** the lattice point with coordinates in [-5, 5] that projects to (x, y), by meeting in the middle */
  static long[] latticePoint(Family f, double x, double y) {
    int n = f.n, R = 5, h = n / 2;
    int side = 2 * R + 1;
    int c1 = 1;
    for (int j = 0; j < h; j++)
      c1 *= side;
    java.util.HashMap table = new java.util.HashMap();
    double cell = 1e-4;
    for (int code = 0; code < c1; code++) {
      int cc = code;
      double re = 0, im = 0;
      for (int j = 0; j < h; j++) {
        int d = cc % side - R;
        cc /= side;
        re += d * f.wr[j];
        im += d * f.wi[j];
      }
      String key = Math.round(re / cell) + "," + Math.round(im / cell);
      java.util.ArrayList l = (java.util.ArrayList) table.get(key);
      if (l == null) {
        l = new java.util.ArrayList();
        table.put(key, l);
      }
      l.add(Integer.valueOf(code));
    }
    int c2 = 1;
    for (int j = h; j < n; j++)
      c2 *= side;
    for (int code = 0; code < c2; code++) {
      int cc = code;
      double re = 0, im = 0;
      int[] hiD = new int[n - h];
      for (int j = h; j < n; j++) {
        int d = cc % side - R;
        cc /= side;
        hiD[j - h] = d;
        re += d * f.wr[j];
        im += d * f.wi[j];
      }
      double tx = x - re, ty = y - im;
      long kx = Math.round(tx / cell), ky = Math.round(ty / cell);
      for (int dx = -1; dx <= 1; dx++)
        for (int dy = -1; dy <= 1; dy++) {
          java.util.ArrayList l = (java.util.ArrayList) table.get((kx + dx) + "," + (ky + dy));
          if (l == null)
            continue;
          for (int q = 0; q < l.size(); q++) {
            int lc = ((Integer) l.get(q)).intValue();
            long[] v = new long[n];
            for (int j = 0; j < h; j++) {
              v[j] = lc % side - R;
              lc /= side;
            }
            for (int j = h; j < n; j++)
              v[j] = hiD[j - h];
            if (Math.abs(projR(f, v) - x) < 1e-9 && Math.abs(projI(f, v) - y) < 1e-9)
              return v;
          }
        }
    }
    return null;
  }

  // =============================================================================================
  // the exact test: neighbour graph in Z[w]

  /**
   * Builds the neighbour graph of a candidate. Returns false on an overlap (two pieces coincide somewhere)
   * or when the graph grows past MAX_NODES. With full = true the derived data is computed too: complex
   * maps, areas, centroids, radii, boundary graph, boundary dimension.
   */
  static boolean finishTile(Tile t, boolean full) {
    Family f = t.fam;
    int m = f.nSets, n = f.n;
    // complex maps
    t.mr = new double[m][];
    t.mi = new double[m][];
    t.tr = new double[m][];
    t.ti = new double[m][];
    for (int i = 0; i < m; i++) {
      int np = f.pTarget[i].length;
      t.mr[i] = new double[np];
      t.mi[i] = new double[np];
      t.tr[i] = new double[np];
      t.ti[i] = new double[np];
      for (int a = 0; a < np; a++) {
        double qr = f.ur[t.pUnit[i][a]], qi = f.ui[t.pUnit[i][a]];
        for (int j = 0; j < f.pPower[i][a]; j++) {
          double tq = qr * f.zr - qi * f.zi;
          qi = qr * f.zi + qi * f.zr;
          qr = tq;
        }
        t.mr[i][a] = qr;
        t.mi[i][a] = qi;
        t.tr[i][a] = projR(f, t.pT[i][a]);
        t.ti[i][a] = projI(f, t.pT[i][a]);
      }
    }
    // bounding radii around the origin
    double[] rad0 = new double[m];
    for (int it = 0; it < 2000; it++) {
      double delta = 0;
      for (int i = 0; i < m; i++) {
        double r = 0;
        for (int a = 0; a < f.pTarget[i].length; a++)
          r = Math.max(r, Math.hypot(t.tr[i][a], t.ti[i][a]) + Math.pow(f.k, f.pPower[i][a]) * rad0[f.pTarget[i][a]]);
        delta = Math.max(delta, Math.abs(r - rad0[i]));
        rad0[i] = r;
      }
      if (delta < 1e-12)
        break;
    }
    // inverse pieces: f^-1(x) = u^-1 z^-p x - u^-1 w^p t   (stored as unit, power, translation)
    int[][] iu = new int[m][];
    long[][][] it0 = new long[m][][];
    for (int i = 0; i < m; i++) {
      int np = f.pTarget[i].length;
      iu[i] = new int[np];
      it0[i] = new long[np][];
      for (int a = 0; a < np; a++) {
        iu[i][a] = f.uinv[t.pUnit[i][a]];
        long[] v = mul(f, f.units[iu[i][a]], mul(f, f.wpow[f.pPower[i][a]], t.pT[i][a]));
        for (int j = 0; j < n; j++)
          v[j] = -v[j];
        it0[i][a] = v;
      }
    }
    Graph g = new Graph(n, full);
    g.f = f;
    g.t = t;
    g.rad = rad0;
    // level-1 pairs: f_a^-1 f_b for distinct pieces of the same set
    int[][][] pairNode = new int[m][][];
    for (int i = 0; i < m; i++) {
      int np = f.pTarget[i].length;
      pairNode[i] = new int[np][np];
      for (int a = 0; a < np; a++)
        for (int b = 0; b < np; b++) {
          pairNode[i][a][b] = -1;
          if (a == b)
            continue;
          // f_a^-1 o f_b = (u_a^-1 u_b, p_b - p_a, u_a^-1 w^pa (t_b - t_a))
          long[] d = new long[n];
          for (int j = 0; j < n; j++)
            d[j] = t.pT[i][b][j] - t.pT[i][a][j];
          long[] s = mul(f, f.units[iu[i][a]], mul(f, f.wpow[f.pPower[i][a]], d));
          int r = g.add(f.pTarget[i][a], f.pTarget[i][b], f.umul[iu[i][a]][t.pUnit[i][b]], f.pPower[i][b] - f.pPower[i][a], s);
          if (r == -2)
            return false;
          pairNode[i][a][b] = r;
        }
    }
    // closure
    int q = 0;
    while (q < g.size) {
      if (g.size > MAX_NODES) {
        t.error = "neighbour graph too large";
        return false;
      }
      int i = g.ni[q], j = g.nj[q], u = g.nu[q], d = g.nd[q];
      long[] s = g.ns[q];
      if (d >= 0) {
        for (int a = 0; a < f.pTarget[i].length; a++) {
          // h2 = f_a^-1 o h = (ua^-1 u, d - pa, ua^-1 w^pa (s - t_a))
          long[] diff = new long[n];
          for (int k = 0; k < n; k++)
            diff[k] = s[k] - t.pT[i][a][k];
          long[] s2 = mul(f, f.units[iu[i][a]], mul(f, f.wpow[f.pPower[i][a]], diff));
          int u2 = f.umul[iu[i][a]][u], d2 = d - f.pPower[i][a], ta = f.pTarget[i][a];
          int mapId = (i << PIECE_BITS) | a;
          if (d == 0) {
            for (int b = 0; b < f.pTarget[j].length; b++) {
              // h2 o f_b = (u2 ub, d2 + pb, u2 w^-d2 t_b + s2)    (d2 < 0)
              long[] s3 = mul(f, f.units[u2], mul(f, f.wpow[-d2], t.pT[j][b]));
              for (int k = 0; k < n; k++)
                s3[k] += s2[k];
              int r = g.add(ta, f.pTarget[j][b], f.umul[u2][t.pUnit[j][b]], d2 + f.pPower[j][b], s3);
              if (r == -2)
                return false;
              if (r >= 0)
                g.edge(q, r, mapId);
            }
          } else {
            int r = g.add(ta, j, u2, d2, s2);
            if (r == -2)
              return false;
            if (r >= 0)
              g.edge(q, r, mapId);
          }
        }
      } else {
        for (int b = 0; b < f.pTarget[j].length; b++) {
          // h o f_b = (u ub, d + pb, u w^-d t_b + s)
          long[] s3 = mul(f, f.units[u], mul(f, f.wpow[-d], t.pT[j][b]));
          for (int k = 0; k < n; k++)
            s3[k] += s[k];
          int r = g.add(i, f.pTarget[j][b], f.umul[u][t.pUnit[j][b]], d + f.pPower[j][b], s3);
          if (r == -2)
            return false;
          if (r >= 0)
            g.edge(q, r, -1);
        }
      }
      q++;
    }
    // trim to nodes with infinite forward paths
    int N = g.size;
    boolean[] alive = new boolean[N];
    int[] outCnt = new int[N];
    for (int a = 0; a < N; a++)
      alive[a] = true;
    // reverse adjacency for trimming
    int[] inStart = new int[N + 1];
    for (int e = 0; e < g.ne; e++)
      inStart[g.ec[e] + 1]++;
    for (int a = 0; a < N; a++)
      inStart[a + 1] += inStart[a];
    int[] inList = new int[g.ne];
    int[] fillPos = new int[N];
    for (int e = 0; e < g.ne; e++) {
      int c = g.ec[e];
      inList[inStart[c] + fillPos[c]++] = e;
      outCnt[g.ep[e]]++;
    }
    int[] stack = new int[N];
    int sp = 0;
    for (int a = 0; a < N; a++)
      if (outCnt[a] == 0) {
        alive[a] = false;
        stack[sp++] = a;
      }
    while (sp > 0) {
      int c = stack[--sp];
      for (int k = inStart[c]; k < inStart[c + 1]; k++) {
        int p = g.ep[inList[k]];
        if (alive[p] && --outCnt[p] == 0) {
          alive[p] = false;
          stack[sp++] = p;
        }
      }
    }
    int nAlive = 0, nb = 0;
    for (int a = 0; a < N; a++)
      if (alive[a]) {
        nAlive++;
        if (g.nd[a] >= 0)
          nb++;
      }
    if (nAlive == 0) {
      t.error = "no neighbours (degenerate)";
      return false;
    }
    t.neighbours = nb;
    // connected (Hata): in every set, the pieces that touch (their pair node survives) link all pieces
    t.connected = true;
    for (int i = 0; i < m && t.connected; i++) {
      int np = f.pTarget[i].length;
      int[] comp = new int[np];
      for (int a = 0; a < np; a++)
        comp[a] = a;
      boolean changed = true;
      while (changed) {
        changed = false;
        for (int a = 0; a < np; a++)
          for (int b = 0; b < np; b++) {
            int r = pairNode[i][a][b];
            if (r >= 0 && alive[r] && comp[a] != comp[b]) {
              int lo = Math.min(comp[a], comp[b]);
              comp[a] = lo;
              comp[b] = lo;
              changed = true;
            }
          }
      }
      for (int a = 0; a < np; a++)
        if (comp[a] != 0)
          t.connected = false;
    }
    // boundary dimension: s with spectral radius of sum scale^s over alive edges equal to 1
    int[] ix = new int[N];
    int c = 0;
    for (int a = 0; a < N; a++)
      ix[a] = alive[a] ? c++ : -1;
    int ne = 0;
    for (int e = 0; e < g.ne; e++)
      if (alive[g.ep[e]] && alive[g.ec[e]])
        ne++;
    int[] ep = new int[ne], ec = new int[ne], em = new int[ne];
    double[] escale = new double[ne];
    ne = 0;
    for (int e = 0; e < g.ne; e++)
      if (alive[g.ep[e]] && alive[g.ec[e]]) {
        ep[ne] = ix[g.ep[e]];
        ec[ne] = ix[g.ec[e]];
        em[ne] = g.em[e];
        escale[ne] = (g.em[e] < 0) ? 1.0 : Math.pow(f.k, f.pPower[g.em[e] >> PIECE_BITS][g.em[e] & PIECE_MASK]);
        ne++;
      }
    t.dim = boundaryDimension(nAlive, ep, ec, escale);
    if (!full)
      return true;

    // the generic description: D = 2, the complex maps as 2 x 2 matrices
    t.name = f.resolved;
    t.D = 2;
    t.nSets = m;
    t.target = f.pTarget;
    t.map = new double[m][][];
    for (int i = 0; i < m; i++) {
      int np = f.pTarget[i].length;
      t.map[i] = new double[np][];
      for (int a = 0; a < np; a++)
        t.map[i][a] = new double[]{t.mr[i][a], -t.mi[i][a], t.mi[i][a], t.mr[i][a], t.tr[i][a], t.ti[i][a]};
    }
    int[] nodeSet = new int[nAlive];
    for (int a = 0; a < N; a++)
      if (alive[a])
        nodeSet[ix[a]] = g.ni[a];
    setBoundary(t, nAlive, nodeSet, ep, ec, em, escale);
    finishRender(t);
    return true;
  }

  private static double[] perron(double[][] M, boolean left) {
    int m = M.length;
    double[] v = new double[m];
    for (int i = 0; i < m; i++)
      v[i] = 1.0;
    for (int it = 0; it < 5000; it++) {
      double[] nv = new double[m];
      double s = 0;
      for (int i = 0; i < m; i++) {
        for (int j = 0; j < m; j++)
          nv[i] += (left ? M[j][i] : M[i][j]) * v[j] + ((i == j) ? v[j] : 0.0);
        s += nv[i];
      }
      for (int i = 0; i < m; i++)
        nv[i] /= s;
      v = nv;
    }
    return v;
  }

  /** right Perron vector of A(s) (power iteration on A + I) */
  private static double[] perronVector(int N, int[] ep, int[] ec, double[] sc, double s) {
    double[] w = new double[sc.length];
    for (int e = 0; e < sc.length; e++)
      w[e] = Math.pow(sc[e], s);
    double[] v = new double[N];
    for (int a = 0; a < N; a++)
      v[a] = 1.0;
    for (int it = 0; it < 1500; it++) {
      double[] nv = new double[N];
      for (int e = 0; e < w.length; e++)
        nv[ep[e]] += w[e] * v[ec[e]];
      double norm = 0;
      for (int a = 0; a < N; a++) {
        nv[a] += v[a];
        norm = Math.max(norm, nv[a]);
      }
      for (int a = 0; a < N; a++)
        v[a] = nv[a] / norm;
    }
    return v;
  }

  /** s with spectral radius of A(s) = sum scale^s equal to 1 (bisection, power iteration on A + I) */
  /**
   * Boundary dimension: the s at which the spectral radius of sum scale^s over the edges is 1. Taken per
   * strongly connected component (each has a simple Perron root, so the Collatz-Wielandt bounds converge even
   * when the whole graph has Jordan blocks, as polygonal outlines do); the dimension is the largest.
   */
  private static double boundaryDimension(int N, int[] ep, int[] ec, double[] sc) {
    double[] nd = componentDims(N, ep, ec, sc, true);
    double best = 0.0;
    for (int a = 0; a < N; a++)
      best = Math.max(best, nd[a]);
    return best;
  }

  /**
   * The dimension of the strongly connected component of every node (0 for components without a cycle). With
   * onlyMax, components that cannot beat the largest found so far are left at 0.
   */
  static double[] componentDims(int N, int[] ep, int[] ec, double[] sc, boolean onlyMax) {
    int E = ep.length;
    int[] start = new int[N + 1];
    for (int e = 0; e < E; e++)
      start[ep[e] + 1]++;
    for (int a = 0; a < N; a++)
      start[a + 1] += start[a];
    int[] adj = new int[E], adjE = new int[E], pos = new int[N];
    for (int e = 0; e < E; e++) {
      int p = ep[e];
      adj[start[p] + pos[p]] = ec[e];
      adjE[start[p] + pos[p]] = e;
      pos[p]++;
    }
    // iterative Tarjan
    int[] index = new int[N], low = new int[N], comp = new int[N], stack = new int[N], callV = new int[N], callI = new int[N];
    boolean[] onStack = new boolean[N];
    java.util.Arrays.fill(index, -1);
    int idx = 0, sp = 0, nComp = 0;
    for (int root = 0; root < N; root++) {
      if (index[root] >= 0)
        continue;
      int cp = 0;
      callV[cp] = root;
      callI[cp] = start[root];
      cp++;
      index[root] = low[root] = idx++;
      stack[sp++] = root;
      onStack[root] = true;
      while (cp > 0) {
        int v = callV[cp - 1];
        if (callI[cp - 1] < start[v + 1]) {
          int w = adj[callI[cp - 1]++];
          if (index[w] < 0) {
            index[w] = low[w] = idx++;
            stack[sp++] = w;
            onStack[w] = true;
            callV[cp] = w;
            callI[cp] = start[w];
            cp++;
          } else if (onStack[w])
            low[v] = Math.min(low[v], index[w]);
        } else {
          if (low[v] == index[v]) {
            int w;
            do {
              w = stack[--sp];
              onStack[w] = false;
              comp[w] = nComp;
            } while (w != v);
            nComp++;
          }
          cp--;
          if (cp > 0) {
            int u = callV[cp - 1];
            low[u] = Math.min(low[u], low[v]);
          }
        }
      }
    }
    // edges inside each component
    int[] cntE = new int[nComp], cntV = new int[nComp], local = new int[N];
    for (int a = 0; a < N; a++)
      local[a] = cntV[comp[a]]++;
    for (int e = 0; e < E; e++)
      if (comp[ep[e]] == comp[ec[e]])
        cntE[comp[ep[e]]]++;
    int[][] cp0 = new int[nComp][], cc0 = new int[nComp][];
    double[][] cs0 = new double[nComp][];
    for (int c = 0; c < nComp; c++) {
      if (cntE[c] == 0)
        continue;
      cp0[c] = new int[cntE[c]];
      cc0[c] = new int[cntE[c]];
      cs0[c] = new double[cntE[c]];
      cntE[c] = 0;
    }
    for (int e = 0; e < E; e++) {
      int c = comp[ep[e]];
      if (c != comp[ec[e]])
        continue;
      cp0[c][cntE[c]] = local[ep[e]];
      cc0[c][cntE[c]] = local[ec[e]];
      cs0[c][cntE[c]] = sc[e];
      cntE[c]++;
    }
    double best = 0.0;
    double[] cd = new double[nComp];
    for (int c = 0; c < nComp; c++) {
      if (cp0[c] == null)
        continue;
      double lo = onlyMax ? best : 0.0;
      // with onlyMax, this component matters only if rho(best) > 1
      if (!rhoAbove1(cntV[c], cp0[c], cc0[c], cs0[c], lo))
        continue;
      double hi = 4.0;
      for (int step = 0; step < 40; step++) {
        double s = 0.5 * (lo + hi);
        if (rhoAbove1(cntV[c], cp0[c], cc0[c], cs0[c], s))
          lo = s;
        else
          hi = s;
      }
      cd[c] = 0.5 * (lo + hi);
      best = Math.max(best, cd[c]);
    }
    double[] nd = new double[N];
    for (int a = 0; a < N; a++)
      nd[a] = cd[comp[a]];
    return nd;
  }

  /** is the Perron root of an irreducible graph with edge weights sc^s above 1? (power iteration on A + I) */
  private static boolean rhoAbove1(int n, int[] ep, int[] ec, double[] sc, double s) {
    double[] w = new double[sc.length];
    for (int e = 0; e < sc.length; e++)
      w[e] = Math.pow(sc[e], s);
    double[] v = new double[n], nv = new double[n];
    java.util.Arrays.fill(v, 1.0);
    double lo = 0, hi = 0;
    for (int it = 0; it < 3000; it++) {
      for (int a = 0; a < n; a++)
        nv[a] = v[a];
      for (int e = 0; e < w.length; e++)
        nv[ep[e]] += w[e] * v[ec[e]];
      lo = Double.MAX_VALUE;
      hi = 0;
      double norm = 0;
      for (int a = 0; a < n; a++) {
        double r = nv[a] / v[a];
        lo = Math.min(lo, r);
        hi = Math.max(hi, r);
        norm = Math.max(norm, nv[a]);
      }
      if (lo > 2.0)
        return true;
      if (hi < 2.0)
        return false;
      if (hi - lo < 1e-12)
        break;
      for (int a = 0; a < n; a++)
        v[a] = nv[a] / norm;
    }
    return lo + hi > 4.0;
  }

  /** neighbour nodes (i, j, unit, power, translation) with exact hashing, plus edges */
  static final class Graph {
    Family f;
    Tile t;
    double[] rad;
    int n;
    int size;
    int[] ni = new int[1024], nj = new int[1024], nu = new int[1024], nd = new int[1024];
    long[][] ns = new long[1024][];
    long[] hk = new long[1 << 16];
    int[] hv = new int[1 << 16];
    int mask = (1 << 16) - 1;
    boolean keepEdges;
    int ne;
    int[] ep = new int[1024], ec = new int[1024], em = new int[1024];

    Graph(int n, boolean keepEdges) {
      this.n = n;
      this.keepEdges = true;
      java.util.Arrays.fill(hv, -1);
    }

    /** node index, -1 if pruned (cannot touch), -2 on an overlap */
    int add(int i, int j, int u, int d, long[] s) {
      Family f = this.f;
      boolean zero = true;
      for (int k = 0; k < n; k++)
        if (s[k] != 0) {
          zero = false;
          break;
        }
      if (zero && d == 0 && u == f.one && i == j)
        return -2;
      double px = projR(f, s), py = projI(f, s);
      if (Math.sqrt(px * px + py * py) > rad[i] + Math.pow(f.k, d) * rad[j] + 1e-9)
        return -1;
      long h = 1469598103934665603L;
      h = (h ^ i) * 1099511628211L;
      h = (h ^ j) * 1099511628211L;
      h = (h ^ u) * 1099511628211L;
      h = (h ^ (d + 1000)) * 1099511628211L;
      for (int k = 0; k < n; k++)
        h = (h ^ s[k]) * 1099511628211L;
      h ^= (h >>> 29);
      int slot = (int) (h & mask);
      while (hv[slot] >= 0) {
        int c = hv[slot];
        if (hk[slot] == h && ni[c] == i && nj[c] == j && nu[c] == u && nd[c] == d && java.util.Arrays.equals(ns[c], s))
          return c;
        slot = (slot + 1) & mask;
      }
      if (size == ni.length) {
        int cap = size * 2;
        ni = grow(ni, cap);
        nj = grow(nj, cap);
        nu = grow(nu, cap);
        nd = grow(nd, cap);
        long[][] nn = new long[cap][];
        System.arraycopy(ns, 0, nn, 0, size);
        ns = nn;
      }
      ni[size] = i;
      nj[size] = j;
      nu[size] = u;
      nd[size] = d;
      ns[size] = s;
      hk[slot] = h;
      hv[slot] = size;
      size++;
      if (size * 2 > mask)
        rehash();
      return size - 1;
    }

    void edge(int p, int c, int mapId) {
      if (ne == ep.length) {
        ep = grow(ep, ne * 2);
        ec = grow(ec, ne * 2);
        em = grow(em, ne * 2);
      }
      ep[ne] = p;
      ec[ne] = c;
      em[ne] = mapId;
      ne++;
    }

    private void rehash() {
      int cap = (mask + 1) * 2;
      long[] nk = new long[cap];
      int[] nv = new int[cap];
      java.util.Arrays.fill(nv, -1);
      int nm = cap - 1;
      for (int s = 0; s <= mask; s++) {
        if (hv[s] < 0)
          continue;
        int slot = (int) (hk[s] & nm);
        while (nv[slot] >= 0)
          slot = (slot + 1) & nm;
        nk[slot] = hk[s];
        nv[slot] = hv[s];
      }
      hk = nk;
      hv = nv;
      mask = nm;
    }

    private static int[] grow(int[] a, int cap) {
      int[] r = new int[cap];
      System.arraycopy(a, 0, r, 0, a.length);
      return r;
    }
  }

  // =============================================================================================
  // generic part of a tile: measures, centroids, radii (any D)

  /** fills weight, pieceScale, pieceCum, area, left, cen, rad from D, nSets, target and map */
  static void finishRender(Tile t) {
    int m = t.nSets, D = t.D;
    t.weight = new double[m][];
    t.pieceScale = new double[m][];
    double wmax = 0;
    for (int i = 0; i < m; i++) {
      int np = t.target[i].length;
      t.weight[i] = new double[np];
      t.pieceScale[i] = new double[np];
      for (int a = 0; a < np; a++) {
        double d = Math.abs(detOf(D, t.map[i][a]));
        t.weight[i][a] = d;
        t.pieceScale[i][a] = Math.pow(d + 1e-300, 1.0 / D);
        wmax = Math.max(wmax, d);
      }
    }
    // maps that flatten everything (determinant 0, like the stem of a fern) still get drawn a little
    for (int i = 0; i < m; i++)
      for (int a = 0; a < t.weight[i].length; a++)
        t.weight[i][a] = Math.max(t.weight[i][a], 0.01 * wmax + 1e-12);
    double[][] M = new double[m][m];
    for (int i = 0; i < m; i++)
      for (int a = 0; a < t.target[i].length; a++)
        M[i][t.target[i][a]] += t.weight[i][a];
    t.area = perron(M, false);
    t.left = perron(M, true);
    t.pieceCum = new double[m][];
    for (int i = 0; i < m; i++) {
      int np = t.target[i].length;
      t.pieceCum[i] = new double[np];
      double acc = 0;
      for (int a = 0; a < np; a++) {
        acc += t.weight[i][a] * t.area[t.target[i][a]] + 1e-300;
        t.pieceCum[i][a] = acc;
      }
    }
    // centroids of the natural measures: c_i = sum_a share_a f_a(c_ta)
    t.cen = new double[m][D];
    double[] tmp = new double[D];
    for (int it = 0; it < 5000; it++) {
      double delta = 0;
      for (int i = 0; i < m; i++) {
        double[] sum = new double[D];
        double tot = t.pieceCum[i][t.pieceCum[i].length - 1];
        for (int a = 0; a < t.target[i].length; a++) {
          int tg = t.target[i][a];
          double w = t.weight[i][a] * t.area[tg] / tot;
          apply(D, t.map[i][a], t.cen[tg], tmp);
          for (int k = 0; k < D; k++)
            sum[k] += w * tmp[k];
        }
        for (int k = 0; k < D; k++) {
          delta = Math.max(delta, Math.abs(sum[k] - t.cen[i][k]));
          t.cen[i][k] = sum[k];
        }
      }
      if (delta < 1e-14)
        break;
    }
    for (int i = 0; i < m; i++)
      for (int k = 0; k < D; k++)
        if (!(Math.abs(t.cen[i][k]) < 1e30)) {
          t.error = "the maps do not contract (the IFS has no attractor)";
          return;
        }
    // radii around the centroids, by a deterministic chaos game
    t.rad = new double[m];
    double[][] w = new double[m][];
    for (int i = 0; i < m; i++)
      w[i] = (double[]) t.cen[i].clone();
    java.util.Random rnd = new java.util.Random(99);
    for (int it = 0; it < 40000; it++) {
      for (int i = 0; i < m; i++) {
        double[] cum = t.pieceCum[i];
        double u = rnd.nextDouble() * cum[cum.length - 1];
        int a = 0;
        while (a < cum.length - 1 && cum[a] < u)
          a++;
        apply(D, t.map[i][a], w[t.target[i][a]], tmp);
        double d = 0;
        for (int k = 0; k < D; k++) {
          w[i][k] = tmp[k];
          d += (tmp[k] - t.cen[i][k]) * (tmp[k] - t.cen[i][k]);
        }
        if (!(d < 1e30)) {
          t.error = "the maps do not contract (the IFS has no attractor)";
          return;
        }
        if (it > 50)
          t.rad[i] = Math.max(t.rad[i], Math.sqrt(d));
      }
    }
    for (int i = 0; i < m; i++)
      if (!(t.rad[i] > 1e-12) || Double.isInfinite(t.rad[i]))
        t.rad[i] = 1;
    if (t.bChild == null) {
      t.bn = 0;
      t.bBySet = new int[m][0];
    }
  }

  /** boundary arrays from an alive-only edge list (shared by the exact and the AIFS neighbour graphs) */
  static void setBoundary(Tile t, int nAlive, int[] nodeSet, int[] ep, int[] ec, int[] em, double[] escale) {
    int ne = ep.length;
    t.bn = nAlive;
    t.bSet = nodeSet;
    int[] cnt = new int[nAlive];
    for (int e = 0; e < ne; e++)
      cnt[ep[e]]++;
    t.bChild = new int[nAlive][];
    t.bMap = new int[nAlive][];
    for (int a = 0; a < nAlive; a++) {
      t.bChild[a] = new int[cnt[a]];
      t.bMap[a] = new int[cnt[a]];
      cnt[a] = 0;
    }
    for (int e = 0; e < ne; e++) {
      int p = ep[e];
      t.bChild[p][cnt[p]] = ec[e];
      t.bMap[p][cnt[p]] = em[e];
      cnt[p]++;
    }
    // natural measure on the outline: edge weight scale^dim times the Perron vector of the child. Nodes that
    // cannot reach a component of full dimension (single touching points, straight pieces of lower
    // dimension) carry no measure; they would otherwise pile up as bright dots.
    double[] pv = perronVector(nAlive, ep, ec, escale, t.dim);
    double[] nd = componentDims(nAlive, ep, ec, escale, false);
    boolean[] reach = new boolean[nAlive];
    for (int a = 0; a < nAlive; a++)
      reach[a] = nd[a] >= t.dim - 1e-6;
    boolean grew = true;
    while (grew) {
      grew = false;
      for (int e = 0; e < ne; e++)
        if (reach[ec[e]] && !reach[ep[e]]) {
          reach[ep[e]] = true;
          grew = true;
        }
    }
    for (int a = 0; a < nAlive; a++)
      if (!reach[a])
        pv[a] = 0.0;
    t.bCum = new double[nAlive][];
    int[] edgeIdx = new int[nAlive];
    for (int a = 0; a < nAlive; a++)
      t.bCum[a] = new double[t.bChild[a].length];
    double[] acc = new double[nAlive];
    for (int e = 0; e < ne; e++) {
      int p = ep[e];
      acc[p] += Math.pow(escale[e], t.dim) * pv[ec[e]];
      t.bCum[p][edgeIdx[p]++] = acc[p];
    }
    int[] perSet = new int[t.nSets];
    for (int a = 0; a < nAlive; a++)
      if (reach[a])
        perSet[nodeSet[a]]++;
    t.bBySet = new int[t.nSets][];
    for (int i = 0; i < t.nSets; i++) {
      t.bBySet[i] = new int[perSet[i]];
      perSet[i] = 0;
    }
    for (int a = 0; a < nAlive; a++)
      if (reach[a])
        t.bBySet[nodeSet[a]][perSet[nodeSet[a]]++] = a;
  }

  // =============================================================================================
  // AIFS: IFStile's text format (blocks, variables, affine algebra, set equations)

  /** one block: @ID:Parent */
  static final class ABlock {
    String id = "", parent = "";
    java.util.ArrayList names = new java.util.ArrayList();     // definition order
    java.util.HashMap defs = new java.util.HashMap();          // name -> expression text
    int index;
  }

  /** a parsed file and its renderable entries */
  static final class AFile {
    java.util.ArrayList blocks = new java.util.ArrayList();
    java.util.HashMap byId = new java.util.HashMap();
    java.util.ArrayList entries;                               // Integer block indices, in file order
    java.util.HashMap tiles = new java.util.HashMap();         // entry index -> Tile
    String error;
  }

  /** a value: number, vector, affine map, union of maps, set expression, template, empty */
  static final class AVal {
    static final int NUM = 0, VEC = 1, MAP = 2, UNION = 3, SETX = 4, TEMPLATE = 5, EMPTY = 6;
    int kind;
    double num;
    double[] vec;
    double[] lin, tr;                          // MAP: n x n row-major, n
    java.util.ArrayList list;                  // UNION: AVal maps; SETX: Object[]{AVal map, String set}
  }

  static final class AError extends RuntimeException {
    AError(String s) {
      super(s);
    }
  }

  static boolean looksLikeAifs(String s) {
    String[] lines = s.split("[\\r\\n]+");
    boolean block = false, eq = false;
    for (int i = 0; i < lines.length; i++) {
      String l = lines[i].trim();
      if (l.startsWith("@") && !l.startsWith("@@"))
        block = true;
      if (l.indexOf('=') > 0 && !l.startsWith("<") && !l.startsWith("#"))
        eq = true;
    }
    return block && eq;
  }

  static AFile parseAifsCached(String text) {
    synchronized (CACHE) {
      String key = "A|" + text.hashCode() + "|" + text.length();
      Object o = CACHE.get(key);
      if (o == null) {
        o = parseAifs(text);
        CACHE.put(key, o);
      }
      return (AFile) o;
    }
  }

  /** splits the text into blocks and statements (a statement may continue over lines while brackets are open) */
  static AFile parseAifs(String text) {
    AFile f = new AFile();
    try {
      // the 3D helpers that IFStile ships as affine3d.inc are always available
      text = text.replaceAll("@@import\\s+affine3d\\.inc", "") + "\n" + AFFINE3D;
      String[] lines = text.split("\\r?\\n");
      ABlock cur = null;
      StringBuilder stmt = null;
      int depth = 0;
      for (int li = 0; li <= lines.length; li++) {
        String l = (li < lines.length) ? lines[li] : "@";
        int hash = l.indexOf('#');
        if (hash >= 0)
          l = l.substring(0, hash);
        String tl = l.trim();
        if (stmt != null && (depth > 0 || stmt.toString().trim().endsWith("="))) {
          if (!(tl.startsWith("@") && depth == 0)) {
            stmt.append(' ').append(tl);
            depth += bracketDelta(tl);
            continue;
          }
        }
        if (stmt != null) {
          addStatement(cur, stmt.toString());
          stmt = null;
          depth = 0;
        }
        if (tl.length() == 0)
          continue;
        if (tl.startsWith("@@"))
          continue;
        if (tl.startsWith("@")) {
          if (li == lines.length)
            break;
          cur = new ABlock();
          String h = tl.substring(1).trim();
          int colon = h.indexOf(':');
          if (colon >= 0) {
            cur.id = h.substring(0, colon).trim();
            cur.parent = h.substring(colon + 1).trim();
          } else
            cur.id = h;
          cur.index = f.blocks.size();
          f.blocks.add(cur);
          if (cur.id.length() > 0)
            f.byId.put(cur.id, cur);
          continue;
        }
        if (cur == null)
          continue;
        if (tl.indexOf('=') < 0)
          continue;
        stmt = new StringBuilder(tl);
        depth = bracketDelta(tl);
      }
    } catch (Exception ex) {
      f.error = "cannot read the AIFS text: " + ex;
    }
    return f;
  }

  private static int bracketDelta(String s) {
    int d = 0;
    for (int i = 0; i < s.length(); i++) {
      char c = s.charAt(i);
      if (c == '[' || c == '(')
        d++;
      else if (c == ']' || c == ')')
        d--;
    }
    return d;
  }

  private static void addStatement(ABlock b, String st) {
    if (b == null)
      return;
    int eq = st.indexOf('=');
    if (eq <= 0)
      return;
    String name = st.substring(0, eq).trim();
    String rhs = st.substring(eq + 1).trim();
    if (name.length() == 0 || name.indexOf(' ') >= 0)
      return;
    if (!b.defs.containsKey(name))
      b.names.add(name);
    b.defs.put(name, rhs);
  }

  /** the definition text of a name, looked up along the parent chain */
  private static String lookupDef(AFile f, ABlock b, String name) {
    int guard = 0;
    while (b != null && guard++ < 64) {
      Object o = b.defs.get(name);
      if (o != null)
        return (String) o;
      b = (b.parent.length() > 0) ? (ABlock) f.byId.get(b.parent) : null;
    }
    return null;
  }

  /** all names visible in a block (own and inherited), in definition order (parents first) */
  private static java.util.ArrayList visibleNames(AFile f, ABlock b) {
    java.util.ArrayList chain = new java.util.ArrayList();
    int guard = 0;
    while (b != null && guard++ < 64) {
      chain.add(0, b);
      b = (b.parent.length() > 0) ? (ABlock) f.byId.get(b.parent) : null;
    }
    java.util.ArrayList out = new java.util.ArrayList();
    java.util.HashSet seen = new java.util.HashSet();
    for (int i = 0; i < chain.size(); i++) {
      ABlock c = (ABlock) chain.get(i);
      for (int k = 0; k < c.names.size(); k++)
        if (seen.add(c.names.get(k)))
          out.add(c.names.get(k));
    }
    return out;
  }

  /** the list of renderable entries: blocks that are not hidden and whose set equations evaluate */
  static java.util.ArrayList aifsEntries(AFile f) {
    synchronized (f) {
      if (f.entries != null)
        return f.entries;
      f.entries = new java.util.ArrayList();
      for (int bi = 0; bi < f.blocks.size(); bi++) {
        ABlock b = (ABlock) f.blocks.get(bi);
        String a = lookupDefOwn(b, "$a");
        if (a != null && a.indexOf('h') >= 0)
          continue;
        try {
          ASystem sys = evalSystem(f, b);
          if (sys != null)
            f.entries.add(Integer.valueOf(bi));
        } catch (Exception ex) {
          // not renderable (template, function block, error)
        }
      }
      return f.entries;
    }
  }

  private static String lookupDefOwn(ABlock b, String name) {
    Object o = b.defs.get(name);
    return (o == null) ? null : (String) o;
  }

  /** the evaluated system of one block: sets, pieces (n-dimensional maps), projection */
  static final class ASystem {
    int n;
    String name;
    java.util.ArrayList setNames = new java.util.ArrayList();
    double[][][] lin, tr;          // per set, per piece
    int[][] target;
    double[] subM;                 // matrix of $subspace, or null
    int[] subBlocks;
  }

  static ASystem evalSystem(AFile f, ABlock b) {
    ACtx c = new ACtx(f, b, null);
    String dimS = lookupDef(f, b, "$dim");
    c.n = (dimS != null) ? (int) Math.round(c.evalText(dimS).num) : 2;
    if (c.n < 1 || c.n > 8)
      throw new AError("$dim " + c.n + " not supported");
    // sets: names that lie on a cycle of references, or depend on such names
    java.util.ArrayList names = visibleNames(f, b);
    int nn = names.size();
    java.util.HashMap idx = new java.util.HashMap();
    for (int i = 0; i < nn; i++)
      idx.put(names.get(i), Integer.valueOf(i));
    boolean[][] dep = new boolean[nn][nn];
    for (int i = 0; i < nn; i++) {
      String nm = (String) names.get(i);
      if (nm.startsWith("$"))
        continue;
      String def = lookupDef(f, b, nm);
      java.util.ArrayList ids = identifiers(def);
      for (int k = 0; k < ids.size(); k++) {
        Object o = idx.get(ids.get(k));
        if (o != null)
          dep[i][((Integer) o).intValue()] = true;
      }
    }
    // transitive closure
    for (int k = 0; k < nn; k++)
      for (int i = 0; i < nn; i++)
        if (dep[i][k])
          for (int j = 0; j < nn; j++)
            if (dep[k][j])
              dep[i][j] = true;
    boolean[] isSet = new boolean[nn];
    for (int i = 0; i < nn; i++)
      isSet[i] = dep[i][i];
    for (int i = 0; i < nn; i++)
      for (int j = 0; j < nn; j++)
        if (dep[i][j] && dep[j][j])
          isSet[i] = true;
    ASystem sys = new ASystem();
    sys.n = c.n;
    for (int i = 0; i < nn; i++)
      if (isSet[i])
        sys.setNames.add(names.get(i));
    if (sys.setNames.size() == 0)
      return null;
    c.sets = new java.util.HashSet(sys.setNames);
    int m = sys.setNames.size();
    sys.lin = new double[m][][];
    sys.tr = new double[m][][];
    sys.target = new int[m][];
    for (int i = 0; i < m; i++) {
      String nm = (String) sys.setNames.get(i);
      AVal v = c.evalText(lookupDef(f, b, nm));
      if (v.kind != AVal.SETX || v.list.size() == 0)
        throw new AError("set " + nm + " is not a union of maps of sets");
      int np = v.list.size();
      sys.lin[i] = new double[np][];
      sys.tr[i] = new double[np][];
      sys.target[i] = new int[np];
      for (int a = 0; a < np; a++) {
        Object[] pr = (Object[]) v.list.get(a);
        AVal mp = (AVal) pr[0];
        sys.lin[i][a] = mp.lin;
        sys.tr[i][a] = mp.tr;
        sys.target[i][a] = sys.setNames.indexOf(pr[1]);
        if (sys.target[i][a] < 0)
          throw new AError("unknown set " + pr[1]);
      }
    }
    String nmS = lookupDef(f, b, "$n");
    sys.name = (nmS != null) ? nmS : ("block " + b.index);
    String sub = lookupDef(f, b, "$subspace");
    if (sub != null) {
      String[] parts = sub.trim().split("\\s+");
      AVal M = c.toMap(c.evalText(parts[0]));
      sys.subM = M.lin;
      sys.subBlocks = new int[parts.length - 1];
      for (int k = 1; k < parts.length; k++)
        sys.subBlocks[k - 1] = Integer.parseInt(parts[k]);
    }
    return sys;
  }

  private static java.util.ArrayList identifiers(String s) {
    java.util.ArrayList out = new java.util.ArrayList();
    if (s == null)
      return out;
    java.util.regex.Matcher m = java.util.regex.Pattern.compile("[$&]?[A-Za-z_][A-Za-z0-9_]*").matcher(s);
    while (m.find())
      out.add(m.group());
    return out;
  }

  /** evaluation context: one block (plus parents), arguments of a block call, memoized values */
  static final class ACtx {
    AFile f;
    ABlock b;
    int n = 2;
    java.util.HashMap args;
    java.util.HashMap memo = new java.util.HashMap();
    java.util.HashSet busy = new java.util.HashSet();
    java.util.HashSet sets = new java.util.HashSet();
    // parser state
    String src;
    int pos;
    int depthGuard;

    ACtx(AFile f, ABlock b, java.util.HashMap args) {
      this.f = f;
      this.b = b;
      this.args = args;
    }

    AVal evalText(String text) {
      if (text == null)
        throw new AError("missing definition");
      String saveSrc = src;
      int savePos = pos;
      src = text;
      pos = 0;
      try {
        AVal v = parseUnion();
        skipWs();
        if (pos < src.length())
          throw new AError("unexpected '" + src.substring(pos, Math.min(src.length(), pos + 10)) + "'");
        return v;
      } finally {
        src = saveSrc;
        pos = savePos;
      }
    }

    AVal lookup(String name) {
      if (args != null && args.containsKey(name))
        return (AVal) args.get(name);
      if (sets.contains(name)) {
        AVal v = new AVal();
        v.kind = AVal.SETX;
        v.list = new java.util.ArrayList();
        v.list.add(new Object[]{identityMap(), name});
        return v;
      }
      Object o = memo.get(name);
      if (o != null)
        return (AVal) o;
      if ("$i".equals(name))
        return identityMap();
      if ("$e".equals(name)) {
        AVal v = new AVal();
        v.kind = AVal.EMPTY;
        return v;
      }
      if ("$dim".equals(name))
        return num(n);
      if ("$time".equals(name) && lookupDef(f, b, name) == null)
        return num(0);
      String def = lookupDef(f, b, name);
      if (def == null)
        throw new AError("undefined: " + name);
      if (!busy.add(name))
        throw new AError("circular definition: " + name);
      if (++depthGuard > 2000)
        throw new AError("too deep");
      AVal v;
      try {
        v = evalText(def);
      } finally {
        busy.remove(name);
        depthGuard--;
      }
      if (!name.startsWith("&"))
        memo.put(name, v);
      return v;
    }

    // ---- parser (recursive descent) ----
    void skipWs() {
      while (pos < src.length() && Character.isWhitespace(src.charAt(pos)))
        pos++;
    }

    boolean peek(char c) {
      skipWs();
      return pos < src.length() && src.charAt(pos) == c;
    }

    void expect(char c) {
      skipWs();
      if (pos >= src.length() || src.charAt(pos) != c)
        throw new AError("expected '" + c + "'");
      pos++;
    }

    AVal parseUnion() {
      AVal v = parseSum();
      while (peek('|')) {
        pos++;
        v = union(v, parseSum());
      }
      return v;
    }

    AVal parseSum() {
      AVal v = parseTerm();
      while (true) {
        if (peek('+')) {
          pos++;
          v = add(v, parseTerm(), 1);
        } else if (peek('-')) {
          pos++;
          v = add(v, parseTerm(), -1);
        } else
          return v;
      }
    }

    AVal parseTerm() {
      AVal v = parseUnary();
      while (true) {
        if (peek('*')) {
          pos++;
          v = mul(v, parseUnary());
        } else if (peek('/')) {
          pos++;
          AVal d = parseUnary();
          if (d.kind != AVal.NUM)
            throw new AError("division by a non-number");
          v = (v.kind == AVal.NUM) ? num(v.num / d.num) : mul(v, num(1.0 / d.num));
        } else
          return v;
      }
    }

    AVal parseUnary() {
      if (peek('-')) {
        pos++;
        AVal v = parseUnary();
        return (v.kind == AVal.NUM) ? num(-v.num) : mul(num(-1), v);
      }
      if (peek('+')) {
        pos++;
        return parseUnary();
      }
      return parsePower();
    }

    AVal parsePower() {
      AVal v = parsePostfix();
      if (peek('^')) {
        pos++;
        AVal e = parseUnary();
        if (e.kind != AVal.NUM)
          throw new AError("exponent must be a number");
        return power(v, e.num);
      }
      return v;
    }

    AVal parsePostfix() {
      AVal v = parsePrimary();
      while (peek('[')) {
        pos++;
        AVal k = parseUnion();
        expect(']');
        if (v.kind != AVal.VEC || k.kind != AVal.NUM)
          throw new AError("bad index");
        int i = (int) Math.round(k.num);
        if (i < 0 || i >= v.vec.length)
          throw new AError("index out of range");
        v = num(v.vec[i]);
      }
      return v;
    }

    AVal parsePrimary() {
      skipWs();
      if (pos >= src.length())
        throw new AError("unexpected end");
      char ch = src.charAt(pos);
      if (ch == '(') {
        pos++;
        AVal v = parseUnion();
        expect(')');
        return v;
      }
      if (ch == '[') {
        pos++;
        java.util.ArrayList items = new java.util.ArrayList();
        skipWs();
        if (!peek(']')) {
          while (true) {
            items.add(parseUnion());
            if (peek(',')) {
              pos++;
              skipWs();
              if (peek(']'))
                break;
              continue;
            }
            break;
          }
        }
        expect(']');
        double[] v = new double[items.size()];
        for (int i = 0; i < v.length; i++) {
          AVal it = (AVal) items.get(i);
          if (it.kind == AVal.TEMPLATE)
            return template();
          if (it.kind != AVal.NUM)
            throw new AError("vectors of non-numbers are not supported");
          v[i] = it.num;
        }
        AVal r = new AVal();
        r.kind = AVal.VEC;
        r.vec = v;
        return r;
      }
      if (Character.isDigit(ch) || ch == '.') {
        int st = pos;
        while (pos < src.length() && (Character.isDigit(src.charAt(pos)) || src.charAt(pos) == '.'))
          pos++;
        if (pos < src.length() && (src.charAt(pos) == 'e' || src.charAt(pos) == 'E') && pos + 1 < src.length()
            && (Character.isDigit(src.charAt(pos + 1)) || src.charAt(pos + 1) == '-' || src.charAt(pos + 1) == '+')) {
          pos += 2;
          while (pos < src.length() && Character.isDigit(src.charAt(pos)))
            pos++;
        }
        return num(Double.parseDouble(src.substring(st, pos)));
      }
      if (Character.isLetter(ch) || ch == '_' || ch == '$' || ch == '&') {
        int st = pos;
        pos++;
        while (pos < src.length() && (Character.isLetterOrDigit(src.charAt(pos)) || src.charAt(pos) == '_'))
          pos++;
        String id = src.substring(st, pos);
        if (peek('(')) {
          pos++;
          java.util.ArrayList args = new java.util.ArrayList();
          if (!peek(')')) {
            while (true) {
              args.add(parseUnion());
              if (peek(',')) {
                pos++;
                continue;
              }
              break;
            }
          }
          expect(')');
          return call(id, args);
        }
        return lookup(id);
      }
      throw new AError("unexpected '" + ch + "'");
    }

    // ---- values ----
    AVal num(double d) {
      AVal v = new AVal();
      v.kind = AVal.NUM;
      v.num = d;
      return v;
    }

    AVal template() {
      AVal v = new AVal();
      v.kind = AVal.TEMPLATE;
      return v;
    }

    AVal identityMap() {
      AVal v = new AVal();
      v.kind = AVal.MAP;
      v.lin = new double[n * n];
      v.tr = new double[n];
      for (int k = 0; k < n; k++)
        v.lin[k * n + k] = 1.0;
      return v;
    }

    /** numbers become scalings, vectors of length n translations, of length n*n matrices */
    AVal toMap(AVal a) {
      if (a.kind == AVal.MAP)
        return a;
      if (a.kind == AVal.NUM) {
        AVal v = identityMap();
        for (int k = 0; k < n; k++)
          v.lin[k * n + k] = a.num;
        return v;
      }
      if (a.kind == AVal.VEC) {
        AVal v = identityMap();
        if (a.vec.length == n) {
          for (int k = 0; k < n; k++)
            v.tr[k] = a.vec[k];
          return v;
        }
        if (a.vec.length == n * n) {
          v.lin = (double[]) a.vec.clone();
          return v;
        }
        throw new AError("a vector of length " + a.vec.length + " is neither a translation nor a matrix in dimension " + n);
      }
      if (a.kind == AVal.TEMPLATE)
        throw new AError("template");
      throw new AError("not a map");
    }

    AVal composeMaps(AVal a, AVal b) {
      AVal f = toMap(a), g = toMap(b);
      AVal r = new AVal();
      r.kind = AVal.MAP;
      r.lin = new double[n * n];
      r.tr = new double[n];
      for (int i = 0; i < n; i++) {
        for (int j = 0; j < n; j++) {
          double s = 0;
          for (int k = 0; k < n; k++)
            s += f.lin[i * n + k] * g.lin[k * n + j];
          r.lin[i * n + j] = s;
        }
        double s = f.tr[i];
        for (int k = 0; k < n; k++)
          s += f.lin[i * n + k] * g.tr[k];
        r.tr[i] = s;
      }
      return r;
    }

    AVal mul(AVal a, AVal b) {
      if (a.kind == AVal.TEMPLATE || b.kind == AVal.TEMPLATE)
        return template();
      if (a.kind == AVal.EMPTY || b.kind == AVal.EMPTY) {
        AVal v = new AVal();
        v.kind = AVal.EMPTY;
        return v;
      }
      if (a.kind == AVal.NUM && b.kind == AVal.NUM)
        return num(a.num * b.num);
      if (a.kind == AVal.SETX)
        throw new AError("a set must stand last in a product");
      if (a.kind == AVal.UNION) {
        AVal r = null;
        for (int k = 0; k < a.list.size(); k++) {
          AVal p = mul((AVal) a.list.get(k), b);
          r = (r == null) ? p : union(r, p);
        }
        return r;
      }
      if (b.kind == AVal.SETX) {
        AVal r = new AVal();
        r.kind = AVal.SETX;
        r.list = new java.util.ArrayList();
        for (int k = 0; k < b.list.size(); k++) {
          Object[] pr = (Object[]) b.list.get(k);
          r.list.add(new Object[]{composeMaps(a, (AVal) pr[0]), pr[1]});
        }
        return r;
      }
      if (b.kind == AVal.UNION) {
        AVal r = null;
        for (int k = 0; k < b.list.size(); k++) {
          AVal p = mul(a, (AVal) b.list.get(k));
          r = (r == null) ? p : union(r, p);
        }
        return r;
      }
      return composeMaps(a, b);
    }

    AVal add(AVal a, AVal b, int sign) {
      if (a.kind == AVal.TEMPLATE || b.kind == AVal.TEMPLATE)
        return template();
      if (a.kind == AVal.NUM && b.kind == AVal.NUM)
        return num(a.num + sign * b.num);
      if (a.kind == AVal.VEC && b.kind == AVal.VEC && a.vec.length == b.vec.length && a.vec.length != n && a.vec.length != n * n) {
        AVal r = new AVal();
        r.kind = AVal.VEC;
        r.vec = new double[a.vec.length];
        for (int k = 0; k < r.vec.length; k++)
          r.vec[k] = a.vec[k] + sign * b.vec[k];
        return r;
      }
      AVal f = toMap(a), g = toMap(b);
      AVal r = new AVal();
      r.kind = AVal.MAP;
      r.lin = new double[n * n];
      r.tr = new double[n];
      for (int k = 0; k < n * n; k++)
        r.lin[k] = f.lin[k] + sign * g.lin[k];
      for (int k = 0; k < n; k++)
        r.tr[k] = f.tr[k] + sign * g.tr[k];
      return r;
    }

    AVal union(AVal a, AVal b) {
      if (a.kind == AVal.TEMPLATE || b.kind == AVal.TEMPLATE)
        return template();
      if (a.kind == AVal.EMPTY)
        return b;
      if (b.kind == AVal.EMPTY)
        return a;
      if (a.kind == AVal.SETX || b.kind == AVal.SETX) {
        if (a.kind != AVal.SETX || b.kind != AVal.SETX)
          throw new AError("a union mixes sets and maps");
        AVal r = new AVal();
        r.kind = AVal.SETX;
        r.list = new java.util.ArrayList(a.list);
        r.list.addAll(b.list);
        return r;
      }
      AVal r = new AVal();
      r.kind = AVal.UNION;
      r.list = new java.util.ArrayList();
      if (a.kind == AVal.UNION)
        r.list.addAll(a.list);
      else
        r.list.add(toMap(a));
      if (b.kind == AVal.UNION)
        r.list.addAll(b.list);
      else
        r.list.add(toMap(b));
      return r;
    }

    AVal power(AVal a, double e) {
      if (a.kind == AVal.TEMPLATE)
        return template();
      if (a.kind == AVal.NUM)
        return num(Math.pow(a.num, e));
      int k = (int) Math.round(e);
      if (Math.abs(k - e) > 1e-9)
        throw new AError("maps can only be raised to integer powers");
      AVal base = toMap(a);
      if (k < 0) {
        base = inverseMap(base);
        k = -k;
      }
      AVal r = identityMap();
      for (int i = 0; i < k; i++)
        r = composeMaps(r, base);
      return r;
    }

    AVal inverseMap(AVal f) {
      double[] inv = invert(f.lin, n);
      if (inv == null)
        throw new AError("map is not invertible");
      AVal r = new AVal();
      r.kind = AVal.MAP;
      r.lin = inv;
      r.tr = new double[n];
      for (int i = 0; i < n; i++) {
        double s = 0;
        for (int k = 0; k < n; k++)
          s -= inv[i * n + k] * f.tr[k];
        r.tr[i] = s;
      }
      return r;
    }

    AVal call(String id, java.util.ArrayList a) {
      for (int k = 0; k < a.size(); k++)
        if (((AVal) a.get(k)).kind == AVal.TEMPLATE)
          return template();
      String lid = id.toLowerCase();
      if (id.startsWith("$")) {
        if ("$companion".equals(lid)) {
          // one polynomial: its companion matrix; several: block diagonal of their companions
          int total = 0;
          for (int k = 0; k < a.size(); k++)
            total += vecArg(a, k).length;
          double[] M = new double[total * total];
          int off = 0;
          for (int k = 0; k < a.size(); k++) {
            double[] c = vecArg(a, k);
            int d = c.length;
            for (int i = 1; i < d; i++)
              M[(off + i) * total + off + i - 1] = 1.0;
            for (int i = 0; i < d; i++)
              M[(off + i) * total + off + d - 1] = -c[i];
            off += d;
          }
          AVal r = new AVal();
          r.kind = AVal.VEC;
          r.vec = M;
          return r;
        }
        if ("$diagonal".equals(lid)) {
          double[] c = vecArg(a, 0);
          double[] M = new double[c.length * c.length];
          for (int i = 0; i < c.length; i++)
            M[i * c.length + i] = c[i];
          AVal r = new AVal();
          r.kind = AVal.VEC;
          r.vec = M;
          return r;
        }
        if ("$exchange".equals(lid)) {
          AVal r = identityMap();
          r.lin = new double[n * n];
          for (int i = 0; i < n; i++)
            r.lin[i * n + (n - 1 - i)] = 1.0;
          return r;
        }
        return template();     // $semigroup, $vector, $number, $binary, $integer, $real
      }
      if (a.size() == 1 && ((AVal) a.get(0)).kind == AVal.NUM) {
        double x = ((AVal) a.get(0)).num;
        if ("sin".equals(lid))
          return num(Math.sin(x));
        if ("cos".equals(lid))
          return num(Math.cos(x));
        if ("tan".equals(lid))
          return num(Math.tan(x));
        if ("asin".equals(lid))
          return num(Math.asin(x));
        if ("acos".equals(lid))
          return num(Math.acos(x));
        if ("atan".equals(lid))
          return num(Math.atan(x));
        if ("exp".equals(lid))
          return num(Math.exp(x));
        if ("log".equals(lid))
          return num(Math.log(x));
        if ("floor".equals(lid))
          return num(Math.floor(x));
        if ("ceil".equals(lid))
          return num(Math.ceil(x));
        if ("sqrt".equals(lid))
          return num(Math.sqrt(x));
        if ("abs".equals(lid))
          return num(Math.abs(x));
        if ("arg".equals(lid))
          return num((x < 0) ? Math.PI : 0.0);
      }
      if ("if".equals(lid) && a.size() == 3) {
        AVal c = (AVal) a.get(0);
        return (c.kind == AVal.NUM && c.num > 0) ? (AVal) a.get(1) : (AVal) a.get(2);
      }
      // a block called as a function: its first variables take the arguments, its last one is returned
      ABlock fb = (ABlock) f.byId.get(id);
      if (fb == null)
        throw new AError("unknown function " + id);
      java.util.HashMap args = new java.util.HashMap();
      int ai = 0;
      for (int k = 0; k < fb.names.size() && ai < a.size(); k++)
        if (!((String) fb.names.get(k)).startsWith("$"))
          args.put(fb.names.get(k), a.get(ai++));
      ACtx sub = new ACtx(f, fb, args);
      sub.n = n;
      sub.depthGuard = depthGuard + 1;
      if (sub.depthGuard > 50)
        throw new AError("calls too deep");
      return sub.lookup((String) fb.names.get(fb.names.size() - 1));
    }

    double[] vecArg(java.util.ArrayList a, int k) {
      AVal v = (AVal) a.get(k);
      if (v.kind == AVal.VEC)
        return v.vec;
      if (v.kind == AVal.NUM)
        return new double[]{v.num};
      throw new AError("expected a vector");
    }
  }

  static double[] invert(double[] A, int n) {
    double[] M = (double[]) A.clone();
    double[] I = new double[n * n];
    for (int i = 0; i < n; i++)
      I[i * n + i] = 1.0;
    for (int c = 0; c < n; c++) {
      int p = c;
      for (int r = c + 1; r < n; r++)
        if (Math.abs(M[r * n + c]) > Math.abs(M[p * n + c]))
          p = r;
      if (Math.abs(M[p * n + c]) < 1e-14)
        return null;
      for (int k = 0; k < n; k++) {
        double t = M[c * n + k];
        M[c * n + k] = M[p * n + k];
        M[p * n + k] = t;
        t = I[c * n + k];
        I[c * n + k] = I[p * n + k];
        I[p * n + k] = t;
      }
      double d = M[c * n + c];
      for (int k = 0; k < n; k++) {
        M[c * n + k] /= d;
        I[c * n + k] /= d;
      }
      for (int r = 0; r < n; r++) {
        if (r == c)
          continue;
        double fct = M[r * n + c];
        if (fct == 0.0)
          continue;
        for (int k = 0; k < n; k++) {
          M[r * n + k] -= fct * M[c * n + k];
          I[r * n + k] -= fct * I[c * n + k];
        }
      }
    }
    return I;
  }

  // =============================================================================================
  // projection onto an invariant subspace ($subspace=M i1 i2 ...)

  /**
   * Real Jordan blocks of M (assumed diagonalisable), ordered by |eigenvalue| (largest first), then by argument
   * (0..pi). Returns {P (D x n rows), B (n x D columns)} for the chosen blocks, or null.
   */
  static double[][] subspaceProjection(double[] M, int n, int[] blocks) {
    // characteristic polynomial (Faddeev-LeVerrier), then its roots
    double[] c = new double[n + 1];
    c[n] = 1.0;
    double[] Mk = new double[n * n];
    double[] AM = new double[n * n];
    for (int k = 1; k <= n; k++) {
      // Mk = A * M(k-1) + c(n-k+1) I ; c(n-k) = -tr(A Mk) / k
      double[] prev = Mk;
      Mk = new double[n * n];
      if (k == 1) {
        for (int i = 0; i < n; i++)
          Mk[i * n + i] = 1.0;
      } else {
        for (int i = 0; i < n; i++)
          for (int j = 0; j < n; j++)
            Mk[i * n + j] = AM[i * n + j] + ((i == j) ? c[n - k + 1] : 0.0);
      }
      for (int i = 0; i < n; i++)
        for (int j = 0; j < n; j++) {
          double s = 0;
          for (int q = 0; q < n; q++)
            s += M[i * n + q] * Mk[q * n + j];
          AM[i * n + j] = s;
        }
      double tr = 0;
      for (int i = 0; i < n; i++)
        tr += AM[i * n + i];
      c[n - k] = -tr / k;
    }
    double[][] rts = rootsD(c);
    // distinct eigenvalues with im >= 0, and their multiplicities
    java.util.ArrayList lam = new java.util.ArrayList();
    for (int i = 0; i < rts.length; i++) {
      double re = rts[i][0], im = rts[i][1];
      if (im < -1e-7)
        continue;
      if (Math.abs(im) <= 1e-7)
        im = 0.0;
      boolean dup = false;
      for (int k = 0; k < lam.size(); k++) {
        double[] l = (double[]) lam.get(k);
        if (Math.abs(l[0] - re) < 1e-6 && Math.abs(l[1] - im) < 1e-6) {
          dup = true;
          break;
        }
      }
      if (!dup)
        lam.add(new double[]{re, im});
    }
    // eigenvectors (null space of M - lambda I, complex), each giving one block per null vector
    java.util.ArrayList blocksList = new java.util.ArrayList();   // Object[]{double[] lambda, double[][] basis}
    for (int k = 0; k < lam.size(); k++) {
      double[] l = (double[]) lam.get(k);
      double[][] ns = complexNullSpace(M, n, l[0], l[1]);
      for (int q = 0; q < ns.length; q++) {
        double[] v = ns[q];             // re[0..n-1], im[n..2n-1]
        if (l[1] == 0.0) {
          double[] u = new double[n];
          for (int i = 0; i < n; i++)
            u[i] = v[i];
          blocksList.add(new Object[]{l, new double[][]{u}});
        } else {
          double[] u = new double[n], w = new double[n];
          for (int i = 0; i < n; i++) {
            u[i] = v[i];
            w[i] = -v[n + i];
          }
          blocksList.add(new Object[]{l, new double[][]{u, w}});
        }
      }
    }
    // order: |lambda| descending, then argument ascending
    int nb = blocksList.size();
    for (int i = 0; i < nb; i++)
      for (int j = i + 1; j < nb; j++) {
        double[] a = (double[]) ((Object[]) blocksList.get(i))[0], b = (double[]) ((Object[]) blocksList.get(j))[0];
        double ma = Math.hypot(a[0], a[1]), mb = Math.hypot(b[0], b[1]);
        boolean swap = (mb > ma + 1e-9) || (Math.abs(mb - ma) <= 1e-9 && Math.atan2(b[1], b[0]) < Math.atan2(a[1], a[0]) - 1e-9);
        if (swap) {
          Object t = blocksList.get(i);
          blocksList.set(i, blocksList.get(j));
          blocksList.set(j, t);
        }
      }
    // all basis vectors (columns of E) and the dual rows (E^-1)
    double[] E = new double[n * n];
    int col = 0;
    int[] blockStart = new int[nb + 1];
    for (int bi = 0; bi < nb; bi++) {
      double[][] bs = (double[][]) ((Object[]) blocksList.get(bi))[1];
      blockStart[bi] = col;
      for (int q = 0; q < bs.length; q++) {
        if (col >= n)
          return null;
        for (int i = 0; i < n; i++)
          E[i * n + col] = bs[q][i];
        col++;
      }
    }
    blockStart[nb] = col;
    if (col != n)
      return null;          // not diagonalisable
    double[] Ei = invert(E, n);
    if (Ei == null)
      return null;
    java.util.ArrayList rows = new java.util.ArrayList(), cols = new java.util.ArrayList();
    for (int k = 0; k < blocks.length; k++) {
      int bi = blocks[k];
      if (bi < 0 || bi >= nb)
        return null;
      for (int cc = blockStart[bi]; cc < blockStart[bi + 1]; cc++) {
        double[] r = new double[n], cv = new double[n];
        for (int i = 0; i < n; i++) {
          r[i] = Ei[cc * n + i];
          cv[i] = E[i * n + cc];
        }
        rows.add(r);
        cols.add(cv);
      }
    }
    int D = rows.size();
    if (D < 1 || D > 3)
      return null;
    double[] P = new double[D * n], B = new double[n * D];
    for (int k = 0; k < D; k++) {
      double[] r = (double[]) rows.get(k), cv = (double[]) cols.get(k);
      for (int i = 0; i < n; i++) {
        P[k * n + i] = r[i];
        B[i * D + k] = cv[i];
      }
    }
    return new double[][]{P, B, new double[]{D}};
  }

  /** roots of a real polynomial (low -> high, any leading coefficient) */
  static double[][] rootsD(double[] p) {
    int n = p.length - 1;
    while (n > 0 && Math.abs(p[n]) < 1e-14)
      n--;
    double[][] r = new double[n][];
    if (n == 0)
      return r;
    double lead = p[n];
    double[] cr = new double[n + 1];
    for (int i = 0; i <= n; i++)
      cr[i] = p[i] / lead;
    double[] xr = new double[n], xi = new double[n];
    double bound = 1;
    for (int i = 0; i < n; i++)
      bound = Math.max(bound, Math.abs(cr[i]));
    for (int i = 0; i < n; i++) {
      double a = 2 * Math.PI * i / n + 0.4;
      xr[i] = 0.9 * bound * Math.cos(a);
      xi[i] = 0.9 * bound * Math.sin(a);
    }
    for (int it = 0; it < 4000; it++) {
      double delta = 0;
      for (int i = 0; i < n; i++) {
        double vr = 1, vi = 0;
        for (int j = n - 1; j >= 0; j--) {
          double t = vr * xr[i] - vi * xi[i] + cr[j];
          vi = vr * xi[i] + vi * xr[i];
          vr = t;
        }
        double dr = 1, di = 0;
        for (int j = 0; j < n; j++) {
          if (j == i)
            continue;
          double ar = xr[i] - xr[j], ai = xi[i] - xi[j];
          double t = dr * ar - di * ai;
          di = dr * ai + di * ar;
          dr = t;
        }
        double den = dr * dr + di * di;
        if (den == 0)
          den = 1e-300;
        double qr = (vr * dr + vi * di) / den, qi = (vi * dr - vr * di) / den;
        xr[i] -= qr;
        xi[i] -= qi;
        delta = Math.max(delta, Math.abs(qr) + Math.abs(qi));
      }
      if (delta < 1e-15)
        break;
    }
    for (int i = 0; i < n; i++)
      r[i] = new double[]{xr[i], xi[i]};
    return r;
  }

  /** basis of the complex null space of M - lambda I, each vector as {re..., im...} */
  static double[][] complexNullSpace(double[] M, int n, double lr, double li) {
    double[] ar = new double[n * n], ai = new double[n * n];
    for (int i = 0; i < n; i++)
      for (int j = 0; j < n; j++) {
        ar[i * n + j] = M[i * n + j] - ((i == j) ? lr : 0.0);
        ai[i * n + j] = (i == j) ? -li : 0.0;
      }
    // row reduction with partial pivoting
    int[] pivCol = new int[n];
    int rank = 0;
    double scale = 0;
    for (int k = 0; k < n * n; k++)
      scale = Math.max(scale, Math.hypot(ar[k], ai[k]));
    double tol = 1e-7 * Math.max(1.0, scale);
    for (int c = 0; c < n && rank < n; c++) {
      int p = -1;
      double best = tol;
      for (int r = rank; r < n; r++) {
        double m = Math.hypot(ar[r * n + c], ai[r * n + c]);
        if (m > best) {
          best = m;
          p = r;
        }
      }
      if (p < 0)
        continue;
      for (int k = 0; k < n; k++) {
        double t = ar[rank * n + k];
        ar[rank * n + k] = ar[p * n + k];
        ar[p * n + k] = t;
        t = ai[rank * n + k];
        ai[rank * n + k] = ai[p * n + k];
        ai[p * n + k] = t;
      }
      // normalise the pivot row
      double pr = ar[rank * n + c], pi = ai[rank * n + c], pd = pr * pr + pi * pi;
      for (int k = 0; k < n; k++) {
        double xr = ar[rank * n + k], xi = ai[rank * n + k];
        ar[rank * n + k] = (xr * pr + xi * pi) / pd;
        ai[rank * n + k] = (xi * pr - xr * pi) / pd;
      }
      for (int r = 0; r < n; r++) {
        if (r == rank)
          continue;
        double fr = ar[r * n + c], fi = ai[r * n + c];
        if (fr == 0 && fi == 0)
          continue;
        for (int k = 0; k < n; k++) {
          double xr = ar[rank * n + k], xi = ai[rank * n + k];
          ar[r * n + k] -= fr * xr - fi * xi;
          ai[r * n + k] -= fr * xi + fi * xr;
        }
      }
      pivCol[rank] = c;
      rank++;
    }
    // free columns give the null vectors
    boolean[] isPiv = new boolean[n];
    for (int r = 0; r < rank; r++)
      isPiv[pivCol[r]] = true;
    java.util.ArrayList out = new java.util.ArrayList();
    for (int fcol = 0; fcol < n; fcol++) {
      if (isPiv[fcol])
        continue;
      double[] v = new double[2 * n];
      v[fcol] = 1.0;
      for (int r = 0; r < rank; r++) {
        int pc = pivCol[r];
        v[pc] = -ar[r * n + fcol];
        v[n + pc] = -ai[r * n + fcol];
      }
      out.add(v);
    }
    double[][] res = new double[out.size()][];
    for (int i = 0; i < res.length; i++)
      res[i] = (double[]) out.get(i);
    return res;
  }

  // =============================================================================================
  // AIFS entry -> tile (projection, neighbour graph in n dimensions, outline, dimension)

  static Tile aifsTile(AFile f, int seed) {
    Tile e = new Tile();
    if (f == null) {
      e.error = "no AIFS file";
      return e;
    }
    if (f.error != null) {
      e.error = f.error;
      return e;
    }
    java.util.ArrayList ents = aifsEntries(f);
    if (ents.size() == 0) {
      e.error = "the AIFS text has no complete IFS (only templates?)";
      return e;
    }
    int k = ((seed % ents.size()) + ents.size()) % ents.size();
    synchronized (f) {
      Object o = f.tiles.get(Integer.valueOf(k));
      if (o != null)
        return (Tile) o;
    }
    Tile t;
    try {
      t = buildAifsTile(f, (ABlock) f.blocks.get(((Integer) ents.get(k)).intValue()));
    } catch (Exception ex) {
      t = new Tile();
      t.error = "cannot build entry " + k + ": " + ex;
    }
    synchronized (f) {
      f.tiles.put(Integer.valueOf(k), t);
    }
    return t;
  }

  static Tile buildAifsTile(AFile f, ABlock b) {
    ASystem sys = evalSystem(f, b);
    Tile t = new Tile();
    t.name = sys.name;
    int n = sys.n, m = sys.setNames.size();
    double[] P, B;
    int D;
    if (sys.subM != null) {
      double[][] pr = subspaceProjection(sys.subM, n, sys.subBlocks);
      if (pr == null) {
        t.error = "cannot build the subspace of " + sys.name;
        return t;
      }
      P = pr[0];
      B = pr[1];
      D = (int) pr[2][0];
    } else {
      D = Math.min(n, 3);
      P = new double[D * n];
      B = new double[n * D];
      for (int k = 0; k < D; k++) {
        P[k * n + k] = 1.0;
        B[k * D + k] = 1.0;
      }
    }
    t.D = D;
    t.nSets = m;
    t.target = sys.target;
    t.map = new double[m][][];
    for (int i = 0; i < m; i++) {
      int np = sys.target[i].length;
      t.map[i] = new double[np][];
      for (int a = 0; a < np; a++)
        t.map[i][a] = project(sys.lin[i][a], sys.tr[i][a], n, D, P, B);
    }
    t.dim = Double.NaN;
    t.neighbours = -1;
    finishRender(t);
    if (t.error != null)
      return t;
    try {
      aifsNeighbourGraph(t, sys, P, B, D);
    } catch (Exception ex) {
      t.graphNote = "neighbour graph failed: " + ex;
      t.bn = 0;
      t.bChild = null;
      t.bBySet = new int[m][0];
    }
    return t;
  }

  /** P (A x + b) restricted to the subspace: P A B, P b */
  static double[] project(double[] A, double[] b, int n, int D, double[] P, double[] B) {
    double[] r = new double[D * D + D];
    for (int i = 0; i < D; i++) {
      for (int j = 0; j < D; j++) {
        double s = 0;
        for (int k = 0; k < n; k++) {
          double pa = 0;
          for (int q = 0; q < n; q++)
            pa += P[i * n + q] * A[q * n + k];
          s += pa * B[k * D + j];
        }
        r[i * D + j] = s;
      }
      double s = 0;
      for (int k = 0; k < n; k++)
        s += P[i * n + k] * b[k];
      r[D * D + i] = s;
    }
    return r;
  }

  /** operator 2-norm of a D x D matrix (D <= 3), by power iteration on A^T A */
  static double opNorm(int D, double[] f) {
    double[] v = new double[D];
    for (int k = 0; k < D; k++)
      v[k] = 1.0 / Math.sqrt(D) + 0.01 * k;
    double lam = 0;
    for (int it = 0; it < 60; it++) {
      double[] w = new double[D];
      for (int i = 0; i < D; i++)
        for (int k = 0; k < D; k++)
          w[i] += f[i * D + k] * v[k];
      double[] u = new double[D];
      for (int i = 0; i < D; i++)
        for (int k = 0; k < D; k++)
          u[i] += f[k * D + i] * w[k];
      double nn = 0;
      for (int i = 0; i < D; i++)
        nn += u[i] * u[i];
      nn = Math.sqrt(nn);
      if (nn < 1e-300)
        return 0;
      lam = nn;
      for (int i = 0; i < D; i++)
        v[i] = u[i] / nn;
    }
    return Math.sqrt(lam);
  }

  /**
   * Neighbour graph of an AIFS system in its own n dimensions (exact up to rounding: the maps of lattice tiles
   * have small rational entries), with pruning and scale classes taken in the projected subspace.
   */
  static int NGRAPH_LIMIT = 150000;
  static long NGRAPH_MILLIS = 6000;

  static void aifsNeighbourGraph(Tile t, ASystem sys, double[] P, double[] B, int D) {
    int n = sys.n, m = sys.setNames.size();
    final double EPS = 1e-7;
    // n-dimensional pieces and their inverses, projected norms and scales
    double[][][] F = new double[m][][], Fi = new double[m][][];
    double[][] scale = new double[m][];
    double[] rad = new double[m];
    for (int i = 0; i < m; i++) {
      int np = sys.target[i].length;
      F[i] = new double[np][];
      Fi[i] = new double[np][];
      scale[i] = new double[np];
      for (int a = 0; a < np; a++) {
        F[i][a] = affN(sys.lin[i][a], sys.tr[i][a], n);
        double[] inv = invert(sys.lin[i][a], n);
        if (inv == null)
          { t.graphNote = "fail1"; return; }
        double[] ti = new double[n];
        for (int r = 0; r < n; r++) {
          double s = 0;
          for (int k = 0; k < n; k++)
            s -= inv[r * n + k] * sys.tr[i][a][k];
          ti[r] = s;
        }
        Fi[i][a] = affN(inv, ti, n);
        scale[i][a] = Math.pow(Math.abs(detOf(D, t.map[i][a])) + 1e-300, 1.0 / D);
        if (scale[i][a] >= 1.0 - 1e-9)
          { t.graphNote = "fail2"; return; }      // not contracting in the subspace
      }
    }
    // pieces of incommensurable sizes (like 2/3 and 1/3) give an infinite graph under this expansion rule
    double smin = 1.0;
    for (int i = 0; i < m; i++)
      for (int a = 0; a < scale[i].length; a++)
        smin = Math.min(smin, scale[i][a]);
    for (int i = 0; i < m; i++)
      for (int a = 0; a < scale[i].length; a++) {
        double r = Math.log(scale[i][a]) / Math.log(smin);
        boolean ok = false;
        for (int qd = 1; qd <= 64 && !ok; qd++)
          ok = Math.abs(r * qd - Math.rint(r * qd)) < 1e-7 * qd;
        if (!ok) {
          t.graphNote = "pieces of incommensurable sizes";
          return;
        }
      }
    // bounding radii around the origin in the subspace
    for (int it = 0; it < 4000; it++) {
      double delta = 0;
      for (int i = 0; i < m; i++) {
        double r = 0;
        for (int a = 0; a < sys.target[i].length; a++) {
          double[] mp = t.map[i][a];
          double tn = 0;
          for (int k = 0; k < D; k++)
            tn += mp[D * D + k] * mp[D * D + k];
          r = Math.max(r, Math.sqrt(tn) + opNorm(D, mp) * rad[sys.target[i][a]]);
        }
        delta = Math.max(delta, Math.abs(r - rad[i]));
        rad[i] = r;
      }
      if (delta < 1e-12)
        break;
      for (int i = 0; i < m; i++)
        if (rad[i] > 1e9)
          { t.graphNote = "fail3"; return; }
    }
    NGraph g = new NGraph();
    g.n = n;
    g.D = D;
    g.P = P;
    g.B = B;
    g.rad = rad;
    int[][][] pairNode = new int[m][][];
    for (int i = 0; i < m; i++) {
      int np = sys.target[i].length;
      pairNode[i] = new int[np][np];
      for (int a = 0; a < np; a++)
        for (int b2 = 0; b2 < np; b2++) {
          pairNode[i][a][b2] = -1;
          if (a == b2)
            continue;
          int r = g.add(sys.target[i][a], sys.target[i][b2], composeN(n, Fi[i][a], F[i][b2]));
          if (r == -2)
            { t.graphNote = "fail4"; return; }    // two pieces coincide: not a tile, no outline
          pairNode[i][a][b2] = r;
        }
    }
    long deadline = System.currentTimeMillis() + NGRAPH_MILLIS;
    int q = 0;
    while (q < g.size) {
      if ((q & 255) == 0 && System.currentTimeMillis() > deadline)
        { t.graphNote = "neighbour graph takes too long"; return; }
      if (g.size > NGRAPH_LIMIT)
        { t.graphNote = "fail5"; return; }
      int i = g.ni[q], j = g.nj[q];
      double[] h = (double[]) g.maps.get(q);
      double sg = g.sigma[q];
      if (sg <= 1.0 + 1e-9) {
        boolean both = sg >= 1.0 - 1e-9;
        for (int a = 0; a < sys.target[i].length; a++) {
          double[] h2 = composeN(n, Fi[i][a], h);
          int ta = sys.target[i][a];
          int mapId = (i << PIECE_BITS) | a;
          if (both) {
            for (int b2 = 0; b2 < sys.target[j].length; b2++) {
              int r = g.add(ta, sys.target[j][b2], composeN(n, h2, F[j][b2]));
              if (r == -2)
                { t.graphNote = "fail6"; return; }
              if (r >= 0)
                g.edge(q, r, mapId);
            }
          } else {
            int r = g.add(ta, j, h2);
            if (r == -2)
              { t.graphNote = "fail7"; return; }
            if (r >= 0)
              g.edge(q, r, mapId);
          }
        }
      } else {
        for (int b2 = 0; b2 < sys.target[j].length; b2++) {
          int r = g.add(i, sys.target[j][b2], composeN(n, h, F[j][b2]));
          if (r == -2)
            { t.graphNote = "fail8"; return; }
          if (r >= 0)
            g.edge(q, r, -1);
        }
      }
      q++;
    }
    // trim to nodes with infinite forward paths
    int N = g.size;
    boolean[] alive = new boolean[N];
    int[] outCnt = new int[N];
    java.util.Arrays.fill(alive, true);
    int[] inStart = new int[N + 1];
    for (int e = 0; e < g.ne; e++)
      inStart[g.ec[e] + 1]++;
    for (int a = 0; a < N; a++)
      inStart[a + 1] += inStart[a];
    int[] inList = new int[g.ne];
    int[] fillPos = new int[N];
    for (int e = 0; e < g.ne; e++) {
      int c = g.ec[e];
      inList[inStart[c] + fillPos[c]++] = e;
      outCnt[g.ep[e]]++;
    }
    int[] stack = new int[N];
    int sp = 0;
    for (int a = 0; a < N; a++)
      if (outCnt[a] == 0) {
        alive[a] = false;
        stack[sp++] = a;
      }
    while (sp > 0) {
      int c = stack[--sp];
      for (int k = inStart[c]; k < inStart[c + 1]; k++) {
        int p = g.ep[inList[k]];
        if (alive[p] && --outCnt[p] == 0) {
          alive[p] = false;
          stack[sp++] = p;
        }
      }
    }
    int nAlive = 0, nb = 0;
    int[] ix = new int[N];
    for (int a = 0; a < N; a++) {
      ix[a] = alive[a] ? nAlive++ : -1;
      if (alive[a] && g.sigma[a] <= 1.0 + 1e-9)
        nb++;
    }
    if (nAlive == 0)
      { t.graphNote = "fail9"; return; }
    int ne = 0;
    for (int e = 0; e < g.ne; e++)
      if (alive[g.ep[e]] && alive[g.ec[e]])
        ne++;
    int[] ep = new int[ne], ec = new int[ne], em = new int[ne];
    double[] escale = new double[ne];
    ne = 0;
    for (int e = 0; e < g.ne; e++)
      if (alive[g.ep[e]] && alive[g.ec[e]]) {
        ep[ne] = ix[g.ep[e]];
        ec[ne] = ix[g.ec[e]];
        em[ne] = g.em[e];
        escale[ne] = (g.em[e] < 0) ? 1.0 : scale[g.em[e] >> PIECE_BITS][g.em[e] & PIECE_MASK];
        ne++;
      }
    t.dim = boundaryDimension(nAlive, ep, ec, escale);
    t.neighbours = nb;
    t.connected = true;
    for (int i = 0; i < m && t.connected; i++) {
      int np = sys.target[i].length;
      int[] comp = new int[np];
      for (int a = 0; a < np; a++)
        comp[a] = a;
      boolean changed = true;
      while (changed) {
        changed = false;
        for (int a = 0; a < np; a++)
          for (int b2 = 0; b2 < np; b2++) {
            int r = pairNode[i][a][b2];
            if (r >= 0 && alive[r] && comp[a] != comp[b2]) {
              int lo = Math.min(comp[a], comp[b2]);
              comp[a] = lo;
              comp[b2] = lo;
              changed = true;
            }
          }
      }
      for (int a = 0; a < np; a++)
        if (comp[a] != 0)
          t.connected = false;
    }
    int[] nodeSet = new int[nAlive];
    for (int a = 0; a < N; a++)
      if (alive[a])
        nodeSet[ix[a]] = g.ni[a];
    setBoundary(t, nAlive, nodeSet, ep, ec, em, escale);
  }

  static double[] affN(double[] lin, double[] tr, int n) {
    double[] r = new double[n * n + n];
    System.arraycopy(lin, 0, r, 0, n * n);
    System.arraycopy(tr, 0, r, n * n, n);
    return r;
  }

  static double[] composeN(int n, double[] f, double[] g) {
    return compose(n, f, g);
  }

  static final class NKey {
    final long[] v;
    final int hash;

    NKey(long[] v) {
      this.v = v;
      long h = 1469598103934665603L;
      for (int k = 0; k < v.length; k++)
        h = (h ^ v[k]) * 1099511628211L;
      hash = (int) (h ^ (h >>> 32));
    }

    public int hashCode() {
      return hash;
    }

    public boolean equals(Object o) {
      return (o instanceof NKey) && java.util.Arrays.equals(v, ((NKey) o).v);
    }
  }

  /** nodes (i, j, h) of the n-dimensional neighbour graph, keyed by rounded entries */
  static final class NGraph {
    int n, D;
    double[] P, B, rad;
    int size;
    int[] ni = new int[1024], nj = new int[1024];
    double[] sigma = new double[1024];
    java.util.ArrayList maps = new java.util.ArrayList();
    java.util.HashMap keys = new java.util.HashMap();
    int ne;
    int[] ep = new int[1024], ec = new int[1024], em = new int[1024];

    /** node index, -1 if the two sets cannot touch, -2 if they coincide (identity with the same set) */
    int add(int i, int j, double[] h) {
      int nn = n * n;
      boolean ident = (i == j);
      for (int k = 0; k < nn && ident; k++)
        if (Math.abs(h[k] - (((k / n) == (k % n)) ? 1.0 : 0.0)) > 1e-7)
          ident = false;
      for (int k = 0; k < n && ident; k++)
        if (Math.abs(h[nn + k]) > 1e-7)
          ident = false;
      if (ident)
        return -2;
      // projected translation and linear part
      double[] hp = project(h, sliceT(h, n), n, D, P, B);
      double tn = 0;
      for (int k = 0; k < D; k++)
        tn += hp[D * D + k] * hp[D * D + k];
      double[] lp = new double[D * D];
      System.arraycopy(hp, 0, lp, 0, D * D);
      if (Math.sqrt(tn) > rad[i] + opNorm(D, hp) * rad[j] + 1e-7)
        return -1;
      long[] kv = new long[h.length + 1];
      kv[0] = ((long) i << 32) | j;
      for (int k = 0; k < h.length; k++)
        kv[k + 1] = Math.round(h[k] * 1e6);
      NKey key = new NKey(kv);
      Object o = keys.get(key);
      if (o != null)
        return ((Integer) o).intValue();
      if (size == ni.length) {
        ni = grow(ni, size * 2);
        nj = grow(nj, size * 2);
        double[] s2 = new double[size * 2];
        System.arraycopy(sigma, 0, s2, 0, size);
        sigma = s2;
      }
      ni[size] = i;
      nj[size] = j;
      sigma[size] = Math.pow(Math.abs(detOf(D, hp)) + 1e-300, 1.0 / D);
      maps.add(h);
      keys.put(key, Integer.valueOf(size));
      size++;
      return size - 1;
    }

    void edge(int p, int c, int mapId) {
      if (ne == ep.length) {
        ep = grow(ep, ne * 2);
        ec = grow(ec, ne * 2);
        em = grow(em, ne * 2);
      }
      ep[ne] = p;
      ec[ne] = c;
      em[ne] = mapId;
      ne++;
    }

    private static int[] grow(int[] a, int cap) {
      int[] r = new int[cap];
      System.arraycopy(a, 0, r, 0, a.length);
      return r;
    }
  }

  private static double[] sliceT(double[] h, int n) {
    double[] t = new double[n];
    System.arraycopy(h, n * n, t, 0, n);
    return t;
  }
  // =============================================================================================
  // the built-in library: the sample files that ship with IFStile (gzip + base64), in IFStile's menu order

  static final String[] LIBRARY_NAMES = {"Square", "Ammann_A3", "Ammannn_Beenker", "IR3-211111-90", "IR4-31111111-90", "IR4-32111-60", "IR5-32221111-90", "Misc", "x^2+2", "x^2-2x+2_Twin_Dragon", "x^2-3x+3_Koch_Snowflake", "x^2-4x+5_Pinwheel", "x^2-5x+7_Gosper_Island", "x^2-x+2_Tame_Twin_Dragon", "x^3+2x-1", "x^3+3x-1", "x^3+x^2-1", "x^3+x-1", "x^3-2x^2+3x-1", "x^3-2x^2+x+1", "x^3-3x^2+4x-1", "x^3-x^2+2x+1", "x^3-x^2+2x-1", "x^3-x^2+x+1", "x^4+x^2-1_Golden", "x^4+x+1", "x^4-2x^3-x^2+2x+1_Robinson", "x^4-2x^3-x^2+2x+1_Robinson_90", "x^4-x^3+1", "[3a.b-2a.b][x+1][C12]", "x^3-2", "x^3-N", "Cube", "Tesseract", "Quaquaversal", "Barnsley fern", "Pentadentrite", "IR3", "PedalTriangle", "Cantor set", "Jerusalem cross", "4Gen", "[3D]_Simple", "[3D]_Trees", "[3D]_SelfSim2", "[3D]_Sierpinski", "[3D]_Various", "Animation", "[3D]_Animation", "[a2.b2-b.2a.b2]B4[x^4+x^2-2x+1]"};

  /** IFStile's affine3d.inc, which 3D files import */
  static final String AFFINE3D = "@scale3d\n$a=h\nkx=1\nky=1\nkz=1\nret=[kx,0,0,0,ky,0,0,0,kz]\n\n@rotate3d\n$a=h\nq=[0,0,1]\nang=0\nk1=1\nk2=1\narad=ang*asin(1)/90\nsn=k2*sin(arad)\ncs=k2*cos(arad)\nqn=(q[0]*q[0]+q[1]*q[1]+q[2]*q[2])^(1/2)\nx=q[0]/qn\ny=q[1]/qn\nz=q[2]/qn\na=[(x*x),(x*y),(x*z),(y*x),(y*y),(y*z),(z*x),(z*y),(z*z)]\nb=[0,z,-y,-z,0,x,y,-x,0]\nret=k1*a-(b*sn)-((a-1)*cs)\n\n\n";

  private static final String[] LIB_DATA = {
      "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"
  };

  private static String[] _libTexts;

  /** the parsed library file of a preset (1-based), or null */
  static AFile libraryFile(int preset) {
    if (preset < 1 || preset > LIBRARY_NAMES.length)
      return null;
    synchronized (CACHE) {
      String key = "L|" + preset;
      Object o = CACHE.get(key);
      if (o != null)
        return (AFile) o;
      if (_libTexts == null) {
        _libTexts = new String[LIBRARY_NAMES.length];
        try {
          StringBuilder sb = new StringBuilder();
          for (int i = 0; i < LIB_DATA.length; i++)
            sb.append(LIB_DATA[i]);
          byte[] gz = java.util.Base64.getDecoder().decode(sb.toString());
          java.util.zip.GZIPInputStream in = new java.util.zip.GZIPInputStream(new java.io.ByteArrayInputStream(gz));
          java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
          byte[] buf = new byte[65536];
          int r;
          while ((r = in.read(buf)) > 0)
            out.write(buf, 0, r);
          String all = new String(out.toByteArray(), "UTF-8");
          String[] parts = all.split("\\n@@@@file ");
          for (int i = 1; i < parts.length; i++) {
            int nl = parts[i].indexOf('\n');
            String nm = parts[i].substring(0, nl).trim();
            for (int k = 0; k < LIBRARY_NAMES.length; k++)
              if (LIBRARY_NAMES[k].equals(nm))
                _libTexts[k] = parts[i].substring(nl + 1);
          }
        } catch (Exception ex) {
          System.err.println("ifs_tile: cannot unpack the library: " + ex);
        }
      }
      String text = _libTexts[preset - 1];
      if (text == null)
        return null;
      AFile f = parseAifs(text);
      CACHE.put(key, f);
      return f;
    }
  }

  // =============================================================================================

  @Override
  public String getName() {
    return "ifs_tile";
  }

  @Override
  public String[] getParameterNames() {
    return (preset == 0) ? paramNames : paramNamesLibrary;
  }

  @Override
  public Object[] getParameterValues() {
    Object[] all = new Object[]{
        Integer.valueOf(preset),
        Integer.valueOf(seed),
        Integer.valueOf(set),
        Integer.valueOf(mode),
        Integer.valueOf(level),
        Double.valueOf(size),
        Double.valueOf(rotate),
        Double.valueOf(gap),
        Double.valueOf(edges),
        Integer.valueOf(direct_color),
        Integer.valueOf(dc_level),
        Double.valueOf(dc_scale),
        Double.valueOf(dc_offset),
        Integer.valueOf(dc_wrap),
        Double.valueOf(dc_blend),
        Integer.valueOf(graph),
        Integer.valueOf(connected),
        Integer.valueOf(root),
        Integer.valueOf(range),
        Integer.valueOf(tries)};
    if (preset == 0)
      return all;
    Object[] lib = new Object[paramNamesLibrary.length];
    System.arraycopy(all, 0, lib, 0, lib.length);
    return lib;
  }

  @Override
  public void setParameter(String pName, double pValue) {
    if (PARAM_PRESET.equalsIgnoreCase(pName))
      preset = limitIntVal(Tools.FTOI(pValue), 0, LIBRARY_NAMES.length);
    else if (PARAM_GRAPH.equalsIgnoreCase(pName))
      graph = limitIntVal(Tools.FTOI(pValue), 0, 40);
    else if (PARAM_CONNECTED.equalsIgnoreCase(pName))
      connected = limitIntVal(Tools.FTOI(pValue), 0, 1);
    else if (PARAM_SEED.equalsIgnoreCase(pName))
      seed = limitIntVal(Tools.FTOI(pValue), 0, 100000);
    else if (PARAM_ROOT.equalsIgnoreCase(pName))
      root = limitIntVal(Tools.FTOI(pValue), 0, 20);
    else if (PARAM_RANGE.equalsIgnoreCase(pName))
      range = limitIntVal(Tools.FTOI(pValue), 1, 4);
    else if (PARAM_TRIES.equalsIgnoreCase(pName))
      tries = limitIntVal(Tools.FTOI(pValue), 100, 10000000);
    else if (PARAM_SET.equalsIgnoreCase(pName))
      set = limitIntVal(Tools.FTOI(pValue), -1, 25);
    else if (PARAM_MODE.equalsIgnoreCase(pName))
      mode = limitIntVal(Tools.FTOI(pValue), MODE_ITERATE, MODE_MAP);
    else if (PARAM_LEVEL.equalsIgnoreCase(pName))
      level = limitIntVal(Tools.FTOI(pValue), 0, 30);
    else if (PARAM_SIZE.equalsIgnoreCase(pName))
      size = (Math.abs(pValue) < 1e-9) ? 1e-9 : pValue;
    else if (PARAM_ROTATE.equalsIgnoreCase(pName))
      rotate = pValue;
    else if (PARAM_GAP.equalsIgnoreCase(pName))
      gap = limitVal(pValue, -0.5, 0.95);
    else if (PARAM_EDGES.equalsIgnoreCase(pName))
      edges = limitVal(pValue, 0.0, 1.0);
    else if (PARAM_DIRECT_COLOR.equalsIgnoreCase(pName))
      direct_color = limitIntVal(Tools.FTOI(pValue), DC_OFF, DC_MAX);
    else if (PARAM_DC_LEVEL.equalsIgnoreCase(pName))
      dc_level = limitIntVal(Tools.FTOI(pValue), 0, 30);
    else if (PARAM_DC_SCALE.equalsIgnoreCase(pName))
      dc_scale = pValue;
    else if (PARAM_DC_OFFSET.equalsIgnoreCase(pName))
      dc_offset = pValue;
    else if (PARAM_DC_WRAP.equalsIgnoreCase(pName))
      dc_wrap = limitIntVal(Tools.FTOI(pValue), 0, 3);
    else if (PARAM_DC_BLEND.equalsIgnoreCase(pName))
      dc_blend = limitVal(pValue, 0.0, 1.0);
    else
      throw new IllegalArgumentException(pName);
  }

  @Override
  public String[] getRessourceNames() {
    return ressourceNames;
  }

  @Override
  public byte[][] getRessourceValues() {
    return new byte[][]{
    	(spec != null ? spec : "").getBytes(),
    	preset_reference.getBytes()
    };
  }

  @Override
  public void setRessource(String pName, byte[] pValue) {
    if (RESSOURCE_SPEC.equalsIgnoreCase(pName))
      spec = (pValue != null) ? new String(pValue) : "";
    else if (RESSOURCE_PRESET_REFERENCE.equalsIgnoreCase(pName)) {
      // ignore read-only parameter
    }
    else
      throw new IllegalArgumentException(pName);
  }

  @Override
  public RessourceType getRessourceType(String pName) {
    if (RESSOURCE_SPEC.equalsIgnoreCase(pName))
      return RessourceType.BYTEARRAY;
    else if (RESSOURCE_PRESET_REFERENCE.equalsIgnoreCase(pName))
    	return RessourceType.REFERENCE;
    else
      throw new IllegalArgumentException(pName);
  }

  /** graph, connected, root, range and tries only appear while preset is 0 (the search needs them) */
  @Override
  public boolean dynamicParameterExpansion() {
    return true;
  }

  @Override
  public boolean dynamicParameterExpansion(String pName) {
    return PARAM_PRESET.equalsIgnoreCase(pName);
  }

  @Override
  public void randomize() {
  	preset = (int) (Math.random() * 50) + 1;
  	seed = (int) (Math.random() * 100000);
  	if (Math.random() < 0.75) {
  		set = -1;
  	} else {
  		set = (int) (Math.random() * 26);
  	}
		mode = (int) (Math.random() * 3);
		if (Math.random() < 0.75) {
			level = (int) (Math.random() * 6) + 1;
		} else {
			level = (int) (Math.random() * 30);
		}
		size = Math.random() * 2.0 + 1.0;
		rotate = Math.random() * 360.0 - 180.0;
		if (Math.random() < 0.5) {
			gap = 0.0;
		} else {
			gap = Math.random() * 1.4 - 0.5;
		}
		if (Math.random() < 0.3) {
			edges = 0.0;
		} else {
			edges = Math.random();
		}
		direct_color = (int) (Math.random() * 11);
		dc_level = (int) (Math.random() * 31);
		dc_scale = Math.random() * 8.0 - 4.0;
		dc_offset = Math.random();
		dc_wrap = (int) (Math.random() * 4);
		dc_blend = Math.random();
  }

  @Override
  public VariationFuncType[] getVariationTypes() {
    return new VariationFuncType[]{VariationFuncType.VARTYPE_2D, VariationFuncType.VARTYPE_3D, VariationFuncType.VARTYPE_DC};
  }
}
