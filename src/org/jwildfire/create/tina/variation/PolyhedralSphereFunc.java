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
import org.jwildfire.base.mathlib.MathLib;
import org.jwildfire.create.tina.base.Layer;
import org.jwildfire.create.tina.base.XForm;
import org.jwildfire.create.tina.base.XYZPoint;

/**
 * polyhedral_sphere v1.9 - a spherical / polyhedral kaleidoscope over all 14 families of finite
 * 3D point groups, plus spherical / Euclidean / hyperbolic (p,q,r) triangle groups in the plane.
 *
 * Groups 0-13: a point is turned into a direction on the unit sphere (inverse stereographic
 * projection of its x/y, or its 3D position), folded into a fundamental domain of a finite symmetry
 * group, optionally pulled toward a Wythoff point and/or onto tile edges, given a radius (sphere,
 * polyhedron, stellation, relief, solid or layered fill), unfolded by a uniformly chosen group
 * element, moved by an optional Moebius boost, and projected back to the plane or kept in 3D.
 * Pure reflection groups (0-3) fold through their mirrors; all others fold to the image nearest the
 * Wythoff point (Dirichlet cell).
 *
 * Group 14: the (p,q,r) triangle group, p = order. Spherical if 1/p+1/q+1/r > 1, Euclidean if = 1,
 * hyperbolic (Poincare disk) if < 1. Works in the plane: the point is folded into the triangle by
 * its three mirrors and unfolded by a random reflection word, so the tiling fills outward.
 *
 * Written in the Java 1.4 dialect accepted by the Janino build bundled with JWildfire, so it can be
 * pasted unchanged into custom_wf_full: no for-each, no autoboxing, no static imports, no generics.
 *
 * Parameters
 *   group        symmetry group (Schoenflies symbol, order):
 *                 0 Td  full tetrahedral (24)       7 Th  pyritohedral (24)
 *                 1 Oh  full octahedral (48)        8 Cn  cyclic rotation (n)
 *                 2 Ih  full icosahedral (120)      9 Cnv pyramidal (2n)
 *                 3 Dnh prismatic (4n)             10 Cnh rotation + horizontal mirror (2n)
 *                 4 T   chiral tetrahedral (12)    11 S2n rotoreflection (2n)
 *                 5 O   chiral octahedral (24)     12 Dn  chiral dihedral (2n)
 *                 6 I   chiral icosahedral (60)    13 Dnd antiprismatic (4n)
 *                14 (p,q,r) triangle group in the plane, p = order, q = tri_q, r = tri_r
 *                15 none: no symmetry, only the lift / projection (for wrapping in a final transform)
 *   order        n for the axial groups 3 and 8-13 (1..64); p for group 14 (2..64)
 *   radius       size in flame units
 *   rot_x/y/z    orientation of the symmetry axes, in degrees (group 14: rot_z rotates the tiling)
 *   view_x/y     rotation of the finished shape before projection, in degrees
 *   snap         pull toward the Wythoff point: 0 = pure fold, 1 = collapse onto its orbit
 *   wythoff_a/b/c barycentric weights of the Wythoff point on a reference triangle:
 *                polyhedral families: a = 2-fold, b = 3/4/5-fold, c = 3-fold axis;
 *                axial families: a = main axis, b and c = equatorial points;
 *                group 14: a = vertex with angle pi/p (the centre), b = pi/q vertex, c = pi/r vertex
 *   tiles        0 all tiles, 1 fundamental domain only, 2 rotations only (chiral)
 *   spin         loxodromic twist of the finished shape around the view axis
 *   projection   0 stereographic, 1 Lambert equal-area, 2 orthographic (front half),
 *                3 equirectangular, 4 3D (groups 0-13),
 *                5 sphere chain: the flame iterates exactly as with projection 0 (in the plane) but every
 *                  point is plotted on the sphere, so no final transform is needed. On input the variation
 *                  recognises its own sphere output, undoes this transform's affine and post affine,
 *                  projects back to the plane, re-applies the affine, and continues as projection 0.
 *                  Points from other (planar) transforms are used as they are. Exact when the points
 *                  that reach this transform come from projection-5 transforms of polyhedral_sphere
 *                  (e.g. a flame of polyhedral_sphere transforms); other transforms receiving its output
 *                  see sphere points. Depth options (facet, stellation, relief, thickness, layers,
 *                  depth_twist) shape the output radius exactly as in projection 4: the variation keeps
 *                  a short memory of its own outputs with the plane positions projection 0 would have
 *                  produced, so the chain stays identical to projection 0 whatever the radius
 *   ortho_back   projection 2: 0 = hide the back half, 1 = show it (see-through globe)
 *   lift_scale   size of the plane region that is wrapped onto the sphere: the lift maps the circle of
 *                radius lift_scale to the equator. 0 = use radius (default; required for a consistent
 *                chain when the variation sits in an ordinary transform with projection 0).
 *                radius then only sets the size of the output. In a final transform, set lift_scale to
 *                the size of your flame: if the flame is much smaller than the lift scale, the whole
 *                flame lifts into a small cap around the south pole (a 2-fold axis of Ih) and shows as
 *                a few dots; much larger, and it lifts into a cap around the north pole.
 *   lift         how an incoming 2D point becomes a direction on the sphere:
 *                0 stereographic (the inverse of projection 0; default)
 *                1 matched: the exact inverse of the chosen projection, so that in an ordinary transform
 *                  the variation is P * F * P^-1 for chart P. Only consistent when the other transforms
 *                  work in the same chart; for projection 4 it reads the 3D direction, and points from
 *                  2D variations (z = 0) then all lie on one great circle
 *                input_3d = 1 overrides the lift (direction and distance of the 3D point).
 *
 *   Wrapping a planar flame onto the sphere: keep projection 0 in the ordinary transforms (or no
 *   polyhedral_sphere there at all) and put polyhedral_sphere with group 15 (no symmetry), projection 4
 *   (or 1, 2, 3) and lift_scale = the flame's size in the final transform. With projection 4 in an
 *   ordinary transform the flame's other transforms receive 3D sphere points as their input, which is
 *   a different flame, not the planar one wrapped.
 *
 *   Hidden points (orthographic back half, projection poles) use JWildfire's doHide flag, which
 *   JWildfire carries from one iteration to the next. As in JWildfire's own crop variations, every
 *   visible output clears the flag again, and a hidden orthographic point still gets its position,
 *   so the variation also works in ordinary (non-final) transforms.
 *   direct_color colour written into the palette index:
 *                 0 off                            7 face radial: 0 at the face centre, 1 at its corners
 *                 1 per-tile hue                   8 face bands: each face type gets its own third of
 *                 2 mirror parity                    the palette, with a radial gradient inside it
 *                 3 distance from the Wythoff pt   9 chiral pairs: one hue per rotation, mirror images match
 *                 4 radius / depth                10 tile shift: the flame's own colours, offset per tile
 *                 5 distance to the nearest edge  11 latitude along the view axis (group 14: radius)
 *                 6 face class: the Wythoff face  12 longitude around the view axis (group 14: angle)
 *                   type (0, 0.5, 1)              13 angle around the Wythoff point (pinwheel per tile)
 *                face types are the faces of the uniform polyhedron / tiling generated by the Wythoff
 *                point: one type per triangle vertex (e.g. Ih, Wythoff at a: triangles and pentagons)
 *   dc_scale, dc_offset  colour = raw * dc_scale + dc_offset, then dc_wrap
 *   dc_wrap      0 auto (cyclic modes 1, 9, 10, 12, 13 wrap, the rest clamp), 1 clamp, 2 wrap, 3 mirror
 *   dc_blend     0..1 mix from the incoming colour (0) to the computed colour (1)
 *
 *   --- depth (groups 0-13; projection 4 = 3D and 2 = orthographic) ---
 *   input_3d     1 = fold the input's full 3D position (direction folded, distance kept)
 *   facet        0 = sphere, 1 = flat-faced polyhedron (faces perpendicular to the Wythoff orbit)
 *   stellation   with facet > 0: 0 = convex polyhedron, k = k-th stellation layer (the (k+1)-th face
 *                plane met along each ray). Dodecahedron k=1: small stellated dodecahedron;
 *                octahedron k=1: stella octangula. Rays that meet no further plane are capped
 *   relief       radial bump per tile: r *= 1 + relief * cos(pi * relief_freq * d)
 *   relief_freq  ripple count across a tile
 *   thickness    0 = thin shell, 1 = solid ball; between = hollow shell of that relative depth
 *   layers       0 = continuous fill of the thickness, n > 0 = n nested shells
 *   depth_twist  rotation (degrees) around the view axis from the outer to the inner surface
 *
 *   --- edges ---
 *   edges        0..1: pull each point toward the nearest tile edge (1 = exactly on it: wireframe)
 *   edge_mode    0 = edges of the Wythoff tiles (= the edges of the facet polyhedron),
 *                1 = the mirror lines of the group (chiral groups have none: falls back to 0)
 *
 *   --- Moebius boost ---
 *   boost        groups 0-13: loxodromic flow on the sphere, log of the expansion factor (0 = off);
 *                group 14: moves the viewpoint (hyperbolic / Euclidean translation, spherical rotation)
 *   boost_twist  rotational part of the boost, in degrees (spiral flow)
 *   boost_tilt   groups 0-13: tilt (degrees) of the boost axis away from the view axis;
 *                group 14: direction of travel, in degrees
 *
 *   --- triangle group (group 14) ---
 *   tri_q, tri_r the other two angles pi/q, pi/r (2..64)
 *   tri_depth    maximum length of the random reflection word that unfolds the tiling
 *   tri_model    hyperbolic only: 0 Poincare disk, 1 upper half-plane, 2 Klein disk
 */
public class PolyhedralSphereFunc extends VariationFunc {
  private static final long serialVersionUID = 1L;

  private static final String PARAM_GROUP = "group";
  private static final String PARAM_ORDER = "order";
  private static final String PARAM_RADIUS = "radius";
  private static final String PARAM_ROT_X = "rot_x";
  private static final String PARAM_ROT_Y = "rot_y";
  private static final String PARAM_ROT_Z = "rot_z";
  private static final String PARAM_VIEW_X = "view_x";
  private static final String PARAM_VIEW_Y = "view_y";
  private static final String PARAM_SNAP = "snap";
  private static final String PARAM_WYTHOFF_A = "wythoff_a";
  private static final String PARAM_WYTHOFF_B = "wythoff_b";
  private static final String PARAM_WYTHOFF_C = "wythoff_c";
  private static final String PARAM_TILES = "tiles";
  private static final String PARAM_SPIN = "spin";
  private static final String PARAM_PROJECTION = "projection";
  private static final String PARAM_DIRECT_COLOR = "direct_color";
  private static final String PARAM_INPUT_3D = "input_3d";
  private static final String PARAM_FACET = "facet";
  private static final String PARAM_RELIEF = "relief";
  private static final String PARAM_RELIEF_FREQ = "relief_freq";
  private static final String PARAM_THICKNESS = "thickness";
  private static final String PARAM_LAYERS = "layers";
  private static final String PARAM_DEPTH_TWIST = "depth_twist";
  private static final String PARAM_STELLATION = "stellation";
  private static final String PARAM_EDGES = "edges";
  private static final String PARAM_EDGE_MODE = "edge_mode";
  private static final String PARAM_BOOST = "boost";
  private static final String PARAM_BOOST_TWIST = "boost_twist";
  private static final String PARAM_BOOST_TILT = "boost_tilt";
  private static final String PARAM_TRI_Q = "tri_q";
  private static final String PARAM_TRI_R = "tri_r";
  private static final String PARAM_TRI_DEPTH = "tri_depth";
  private static final String PARAM_TRI_MODEL = "tri_model";
  private static final String PARAM_DC_SCALE = "dc_scale";
  private static final String PARAM_DC_OFFSET = "dc_offset";
  private static final String PARAM_DC_WRAP = "dc_wrap";
  private static final String PARAM_DC_BLEND = "dc_blend";
  private static final String PARAM_ORTHO_BACK = "ortho_back";
  private static final String PARAM_LIFT = "lift";
  private static final String PARAM_LIFT_SCALE = "lift_scale";

  private static final String[] paramNames = {PARAM_GROUP, PARAM_ORDER, PARAM_RADIUS, PARAM_ROT_X, PARAM_ROT_Y, PARAM_ROT_Z,
      PARAM_VIEW_X, PARAM_VIEW_Y, PARAM_SNAP, PARAM_WYTHOFF_A, PARAM_WYTHOFF_B, PARAM_WYTHOFF_C, PARAM_TILES, PARAM_SPIN,
      PARAM_PROJECTION, PARAM_DIRECT_COLOR, PARAM_INPUT_3D, PARAM_FACET, PARAM_RELIEF, PARAM_RELIEF_FREQ, PARAM_THICKNESS,
      PARAM_LAYERS, PARAM_DEPTH_TWIST, PARAM_STELLATION, PARAM_EDGES, PARAM_EDGE_MODE, PARAM_BOOST, PARAM_BOOST_TWIST,
      PARAM_BOOST_TILT, PARAM_TRI_Q, PARAM_TRI_R, PARAM_TRI_DEPTH, PARAM_TRI_MODEL, PARAM_DC_SCALE, PARAM_DC_OFFSET, PARAM_DC_WRAP,
      PARAM_DC_BLEND, PARAM_ORTHO_BACK, PARAM_LIFT, PARAM_LIFT_SCALE};

  public static final int GROUP_TETRAHEDRAL = 0;       // Td
  public static final int GROUP_OCTAHEDRAL = 1;        // Oh
  public static final int GROUP_ICOSAHEDRAL = 2;       // Ih
  public static final int GROUP_DIHEDRAL = 3;          // Dnh
  public static final int GROUP_CHIRAL_TETRAHEDRAL = 4;  // T
  public static final int GROUP_CHIRAL_OCTAHEDRAL = 5;   // O
  public static final int GROUP_CHIRAL_ICOSAHEDRAL = 6;  // I
  public static final int GROUP_PYRITOHEDRAL = 7;        // Th
  public static final int GROUP_CYCLIC = 8;              // Cn
  public static final int GROUP_PYRAMIDAL = 9;           // Cnv
  public static final int GROUP_CYCLIC_HORIZONTAL = 10;  // Cnh
  public static final int GROUP_ROTOREFLECTION = 11;     // S2n
  public static final int GROUP_CHIRAL_DIHEDRAL = 12;    // Dn
  public static final int GROUP_ANTIPRISMATIC = 13;      // Dnd
  public static final int GROUP_TRIANGLE = 14;         // (p,q,r) in the plane
  public static final int GROUP_NONE = 15;             // identity: projection only
  public static final int GROUP_MAX = 15;

  public static final int LIFT_STEREOGRAPHIC = 0;
  public static final int LIFT_MATCHED = 1;

  public static final int TILES_ALL = 0;
  public static final int TILES_FUNDAMENTAL = 1;
  public static final int TILES_ROTATIONS = 2;

  public static final int PROJ_STEREOGRAPHIC = 0;
  public static final int PROJ_LAMBERT = 1;
  public static final int PROJ_ORTHOGRAPHIC = 2;
  public static final int PROJ_EQUIRECTANGULAR = 3;
  public static final int PROJ_3D = 4;
  public static final int PROJ_SPHERE_CHAIN = 5;

  public static final int DC_OFF = 0;
  public static final int DC_TILE = 1;
  public static final int DC_PARITY = 2;
  public static final int DC_WYTHOFF_DIST = 3;
  public static final int DC_DEPTH = 4;
  public static final int DC_EDGE = 5;
  public static final int DC_FACE_CLASS = 6;
  public static final int DC_FACE_RADIAL = 7;
  public static final int DC_FACE_BANDS = 8;
  public static final int DC_CHIRAL = 9;
  public static final int DC_TILE_SHIFT = 10;
  public static final int DC_LATITUDE = 11;
  public static final int DC_LONGITUDE = 12;
  public static final int DC_WYTHOFF_ANGLE = 13;
  public static final int DC_MAX = 13;

  public static final int WRAP_AUTO = 0;
  public static final int WRAP_CLAMP = 1;
  public static final int WRAP_CYCLE = 2;
  public static final int WRAP_MIRROR = 3;

  public static final int EDGE_TILES = 0;
  public static final int EDGE_MIRRORS = 1;

  public static final int MODEL_DISK = 0;
  public static final int MODEL_HALF_PLANE = 1;
  public static final int MODEL_KLEIN = 2;

  private static final int GEOM_SPHERICAL = 0;
  private static final int GEOM_EUCLIDEAN = 1;
  private static final int GEOM_HYPERBOLIC = 2;
  private static final int MAX_TRI_FOLD = 400;
  private static final int MAX_STELLATION = 16;
  private static final double MAX_STELLATION_RADIUS = 8.0; // cap for rays that meet no further face plane

  private static final int FOLD_POLYHEDRAL = 0;   // mirror fold into the (2,3,p) Schwarz triangle
  private static final int FOLD_DIHEDRAL = 1;     // mirror fold into the (2,2,n) triangle
  private static final int FOLD_DIRICHLET = 2;    // nearest image of the Wythoff point

  private static final int MAX_GROUP_SIZE = 512;
  private static final int MAX_FOLD_ITER = 24;
  private static final double GOLDEN = 0.6180339887498949;
  private static final double EPS = 1.0e-10;          // MathLib.SMALL_EPSILON (1e-300) is too small for pole guards
  private static final double MIN_FACE_DIST = 0.05;   // keeps facet finite when the polyhedron would be unbounded

  private int group = GROUP_ICOSAHEDRAL;
  private int order = 6;
  private double radius = 1.0;
  private double rot_x = 0.0;
  private double rot_y = 0.0;
  private double rot_z = 0.0;
  private double view_x = 0.0;
  private double view_y = 0.0;
  private double snap = 0.0;
  private double wythoff_a = 1.0;
  private double wythoff_b = 1.0;
  private double wythoff_c = 1.0;
  private int tiles = TILES_ALL;
  private double spin = 0.0;
  private int projection = PROJ_STEREOGRAPHIC;
  private int direct_color = DC_OFF;
  private int input_3d = 0;
  private double facet = 0.0;
  private double relief = 0.0;
  private double relief_freq = 1.0;
  private double thickness = 0.0;
  private int layers = 0;
  private double depth_twist = 0.0;
  private int stellation = 0;
  private double edges = 0.0;
  private int edge_mode = EDGE_TILES;
  private double boost = 0.0;
  private double boost_twist = 0.0;
  private double boost_tilt = 0.0;
  private int tri_q = 3;
  private int tri_r = 2;
  private int tri_depth = 40;
  private int tri_model = MODEL_DISK;
  private double dc_scale = 1.0;
  private double dc_offset = 0.0;
  private int dc_wrap = WRAP_AUTO;
  private double dc_blend = 1.0;
  private int ortho_back = 0;
  private int lift = LIFT_STEREOGRAPHIC;
  private double lift_scale = 0.0;

  // ---- precomputed in init() ----
  private transient double[][] _elems;     // all group elements, row-major 3x3
  private transient boolean[] _odd;        // det < 0
  private transient int[] _rotIdx;         // indices of det > 0 elements
  private transient int _size, _rotSize;
  private transient double[][] _orbitT;    // g^T U for every element (Dirichlet fold: dot(g q, U) = dot(q, g^T U))
  private transient double[] _orient;      // symmetry orientation M (applied before fold)
  private transient double[] _view;        // view rotation V (applied after unfold)
  private transient double _nx, _ny, _nz;  // polyhedral mirror normal
  private transient double _wedge;         // dihedral half-wedge angle pi/n
  private transient double _ux, _uy, _uz;  // Wythoff point (unit)
  private transient double _maxDist;       // largest angular distance from the Wythoff point inside its tile
  private transient double _faceDist;      // inradius of the facet polyhedron (circumradius 1)
  private transient double _shellCube;     // (1 - thickness)^3 for uniform-volume fill
  private transient int _foldIter;
  private transient int _foldMode;
  private transient int _liftChart;                    // projection whose inverse lifts 2D input (PROJ_STEREOGRAPHIC = classic)
  private transient double _liftR;                     // plane scale of the lift
  // projection 5: this transform's affine (L, t) and the inverses of its affine and post affine
  private transient double[] _affL, _affT, _affInv, _postL, _postInv, _postT;
  // projection 5 memory: recent outputs (as JWildfire stores them) and their projection-0 plane positions.
  // JWildfire gives every render thread its own copy of the flame, so each instance runs one chain
  private static final int CHAIN_MEMORY = 8;
  private transient double[] _memO, _memW;
  private transient int _memN, _memHead;
  private transient boolean _facetClosed;  // facet planes include the antipodal orbit (orbit alone is unbounded)
  private transient double[][] _planes;    // distinct facet plane normals (stellation)
  // edges
  private transient boolean _edgeAB, _edgeAC, _edgeBC; // which Schwarz-triangle sides are tile edges (mirror groups)
  private transient double[][] _edgeNormals;           // Dirichlet groups: unit normals of the cell's bisector planes, or mirror normals
  private transient boolean _edgeAbs;                  // true: distance is |dot| (mirror planes), false: signed (bisectors)
  // boost
  private transient boolean _boostOn;
  private transient double _bScale, _bTwC, _bTwS, _bTiltC, _bTiltS;
  // triangle group (group 14)
  private transient int _tgGeom;
  private transient double _tgAlpha, _tgSinA, _tgCosA;
  private transient double _tgBx, _tgCx, _tgCy;        // B = (_tgBx, 0), C = (_tgCx, _tgCy); A = origin
  private transient double _tgOx, _tgOy, _tgR2, _tgR;  // third mirror circle (spherical / hyperbolic)
  private transient double _tgNx, _tgNy;               // third mirror line normal (Euclidean), pointing away from A
  private transient double _tgUx, _tgUy;               // Wythoff point in the plane
  private transient double _tgMaxDist;                 // largest distance from U to a triangle vertex (colour scale)
  private transient double _tgBoostX, _tgBoostY;       // translation parameter of the boost
  private transient double _tgRotC, _tgRotS;           // rot_z
  // Schwarz-triangle sides (mirror groups): inward normals and end points, order AB, AC, BC
  private transient double[][] _sideN, _sideE1, _sideE2;
  // colouring: chamber (Schwarz triangle of the group or of its parent reflection group)
  private transient double[] _vA, _vB, _vC;            // chamber vertices
  private transient double _dUA, _dUB, _dUC;           // dot(U, vertex): face-class normalisers
  private transient double _aUA, _aUB, _aUC;           // angle(U, vertex): face-radial normalisers
  private transient double[] _tanE1, _tanE2;           // tangent frame at U (pinwheel angle)
  private transient boolean _parentAxial;              // Dirichlet groups: parent is Dnh (else polyhedral)
  private transient int[] _rotKey;                     // chiral-pair key of every element
  // colouring, group 14
  private transient double _tgSA, _tgSB, _tgSC;        // face-class normalisers for U
  private transient double _tgDA, _tgDB, _tgDC;        // distance(U, vertex)
  private transient boolean[] _sideOn;

  @Override
  public void init(FlameTransformationContext pContext, Layer pLayer, XForm pXForm, double pAmount) {
    initBoost();
    _liftChart = (lift == LIFT_MATCHED) ? projection : PROJ_STEREOGRAPHIC;
    _liftR = (lift_scale > 1.0e-9) ? lift_scale : radius;
    initChain(pXForm);
    if (group == GROUP_TRIANGLE) {
      initTriangle();
      return;
    }
    double ax, ay, az, bx, by, bz, cx, cy, cz;
    double[][] elems;
    boolean axial = (group == GROUP_DIHEDRAL) || (group >= GROUP_CYCLIC && group != GROUP_TRIANGLE);
    int n = order;

    if (axial) {
      // reference triangle of Dnh: pole, and two equatorial points pi/n apart
      _wedge = MathLib.M_PI / n;
      double s = MathLib.sin(_wedge), c = MathLib.cos(_wedge);
      ax = 0; ay = 0; az = 1;
      bx = 1; by = 0; bz = 0;
      cx = c; cy = s; cz = 0;
      double[] rotN = rotZ(2.0 * MathLib.M_PI / n);
      double[] rotoRefl = mul(rotZ(MathLib.M_PI / n), diag(1, 1, -1));
      switch (group) {
        case GROUP_CYCLIC:
          elems = closure(new double[][]{rotN});
          break;
        case GROUP_PYRAMIDAL:
          elems = closure(new double[][]{rotN, diag(1, -1, 1)});
          break;
        case GROUP_CYCLIC_HORIZONTAL:
          elems = closure(new double[][]{rotN, diag(1, 1, -1)});
          break;
        case GROUP_ROTOREFLECTION:
          elems = closure(new double[][]{rotoRefl});
          break;
        case GROUP_CHIRAL_DIHEDRAL:
          elems = closure(new double[][]{rotN, diag(1, -1, -1)});
          break;
        case GROUP_ANTIPRISMATIC:
          elems = closure(new double[][]{rotoRefl, diag(1, -1, -1)});
          break;
        case GROUP_NONE:
          elems = closure(new double[0][]);
          break;
        case GROUP_DIHEDRAL:
        default:
          // mirrors: y = 0, the plane through the z axis at angle pi/n, and z = 0
          elems = closure(new double[][]{diag(1, -1, 1), householder(-s, c, 0), diag(1, 1, -1)});
          break;
      }
      _foldMode = (group == GROUP_DIHEDRAL) ? FOLD_DIHEDRAL : FOLD_DIRICHLET;
      _foldIter = 1;
    } else {
      int p;
      if (group == GROUP_TETRAHEDRAL || group == GROUP_CHIRAL_TETRAHEDRAL)
        p = 3;
      else if (group == GROUP_OCTAHEDRAL || group == GROUP_CHIRAL_OCTAHEDRAL || group == GROUP_PYRITOHEDRAL)
        p = 4;
      else
        p = 5;
      double cospin = MathLib.cos(MathLib.M_PI / p);
      double scospin = MathLib.sqrt(0.75 - cospin * cospin);
      // unit normal of the third mirror (Knighty's polyhedral fold)
      _nx = -0.5;
      _ny = -cospin;
      _nz = scospin;
      double[][] full = closure(new double[][]{diag(-1, 1, 1), diag(1, -1, 1), householder(_nx, _ny, _nz)});
      // vertices of the fundamental Schwarz triangle
      ax = 0; ay = 0; az = 1;
      double lb = MathLib.sqrt(scospin * scospin + 0.25);
      bx = scospin / lb; by = 0; bz = 0.5 / lb;
      double lc = MathLib.sqrt(scospin * scospin + cospin * cospin);
      cx = 0; cy = scospin / lc; cz = cospin / lc;

      if (group == GROUP_CHIRAL_TETRAHEDRAL || group == GROUP_CHIRAL_OCTAHEDRAL || group == GROUP_CHIRAL_ICOSAHEDRAL) {
        elems = rotationsOf(full);
      } else if (group == GROUP_PYRITOHEDRAL) {
        // T is the subgroup of O generated by squares (A4 inside S4); Th = T plus its negatives
        double[][] rotO = rotationsOf(full);
        double[][] squares = new double[rotO.length][];
        for (int i = 0; i < rotO.length; i++)
          squares[i] = mul(rotO[i], rotO[i]);
        double[][] t = closure(squares);
        double[][] th = new double[t.length * 2][];
        for (int i = 0; i < t.length; i++) {
          th[i] = t[i];
          th[t.length + i] = scale(t[i], -1.0);
        }
        elems = th;
      } else {
        elems = full;
      }
      _foldMode = (group <= GROUP_ICOSAHEDRAL) ? FOLD_POLYHEDRAL : FOLD_DIRICHLET;
      _foldIter = MAX_FOLD_ITER;
    }

    // Wythoff point
    double wx = wythoff_a * ax + wythoff_b * bx + wythoff_c * cx;
    double wy = wythoff_a * ay + wythoff_b * by + wythoff_c * cy;
    double wz = wythoff_a * az + wythoff_b * bz + wythoff_c * cz;
    double wl = MathLib.sqrt(wx * wx + wy * wy + wz * wz);
    if (wl < EPS) {
      // degenerate weights: fall back to the triangle's centroid
      wx = ax + bx + cx;
      wy = ay + by + cy;
      wz = az + bz + cz;
      wl = MathLib.sqrt(wx * wx + wy * wy + wz * wz);
    }
    _ux = wx / wl;
    _uy = wy / wl;
    _uz = wz / wl;

    setGroup(elems);

    _facetClosed = false;
    if (_foldMode == FOLD_DIRICHLET) {
      // tile = Dirichlet cell of U; its farthest point from U, computed exactly
      double[][] orbit = distinctOrbit(false);
      double minD = coveringCos(orbit);
      _maxDist = MathLib.acos(limitVal(minD, -1.0, 1.0));
      if (minD >= MIN_FACE_DIST) {
        _faceDist = minD;
      } else {
        // the orbit lies in a closed hemisphere (e.g. Cn, Cnv): its faces form an open pyramid.
        // Close it with the antipodal orbit, which keeps the group's symmetry
        double[][] closed = distinctOrbit(true);
        _faceDist = MathLib.max(MIN_FACE_DIST, coveringCos(closed));
        _facetClosed = true;
      }
    } else {
      // tile = Schwarz triangle; its farthest point from U is a vertex
      _maxDist = MathLib.max(angleTo(ax, ay, az), MathLib.max(angleTo(bx, by, bz), angleTo(cx, cy, cz)));
      double da = ax * _ux + ay * _uy + az * _uz;
      double db = bx * _ux + by * _uy + bz * _uz;
      double dc = cx * _ux + cy * _uy + cz * _uz;
      _faceDist = MathLib.max(MIN_FACE_DIST, Math.min(da, Math.min(db, dc)));
    }
    if (_maxDist < EPS)
      _maxDist = 1.0;

    double t = 1.0 - thickness;
    _shellCube = t * t * t;

    // stellation: all distinct face planes
    _planes = (stellation > 0) ? distinctOrbit(_facetClosed) : null;

    // edges
    initEdges(ax, ay, az, bx, by, bz, cx, cy, cz);

    // colouring
    _parentAxial = axial;
    initChamberColour(ax, ay, az, bx, by, bz, cx, cy, cz);

    _orient = eulerDeg(rot_x, rot_y, rot_z);
    _view = eulerDeg(view_x, view_y, 0.0);
  }

  private boolean weightZero(double w) {
    return MathLib.fabs(w) < 1.0e-12 && !(MathLib.fabs(wythoff_a) < 1.0e-12 && MathLib.fabs(wythoff_b) < 1.0e-12 && MathLib.fabs(wythoff_c) < 1.0e-12);
  }

  /**
   * projection 5: the affine JWildfire applies before (post == false) or after (post == true) the
   * variations of this transform, as {L (row-major 3x3), t}, mirroring the None / Flat / Full steps.
   * null = identity.
   */
  private static double[][] xformAffine(XForm x, boolean post) {
    boolean hxy = post ? x.isHasXYPostCoeffs() : x.isHasXYCoeffs();
    boolean hyz = post ? x.isHasYZPostCoeffs() : x.isHasYZCoeffs();
    boolean hzx = post ? x.isHasZXPostCoeffs() : x.isHasZXCoeffs();
    if (!hxy && !hyz && !hzx)
      return null;
    double a00 = post ? x.getXYPostCoeff00() : x.getXYCoeff00(), a01 = post ? x.getXYPostCoeff01() : x.getXYCoeff01();
    double a10 = post ? x.getXYPostCoeff10() : x.getXYCoeff10(), a11 = post ? x.getXYPostCoeff11() : x.getXYCoeff11();
    double a20 = post ? x.getXYPostCoeff20() : x.getXYCoeff20(), a21 = post ? x.getXYPostCoeff21() : x.getXYCoeff21();
    double[] mxy = hxy ? new double[]{a00, a10, 0, a01, a11, 0, 0, 0, 1} : diag(1, 1, 1);
    if (!hyz && !hzx)
      return new double[][]{mxy, new double[]{a20, a21, 0}};
    double b00 = post ? x.getYZPostCoeff00() : x.getYZCoeff00(), b01 = post ? x.getYZPostCoeff01() : x.getYZCoeff01();
    double b10 = post ? x.getYZPostCoeff10() : x.getYZCoeff10(), b11 = post ? x.getYZPostCoeff11() : x.getYZCoeff11();
    double b20 = post ? x.getYZPostCoeff20() : x.getYZCoeff20(), b21 = post ? x.getYZPostCoeff21() : x.getYZCoeff21();
    double c00 = post ? x.getZXPostCoeff00() : x.getZXCoeff00(), c01 = post ? x.getZXPostCoeff01() : x.getZXCoeff01();
    double c10 = post ? x.getZXPostCoeff10() : x.getZXCoeff10(), c11 = post ? x.getZXPostCoeff11() : x.getZXCoeff11();
    double c20 = post ? x.getZXPostCoeff20() : x.getZXCoeff20(), c21 = post ? x.getZXPostCoeff21() : x.getZXCoeff21();
    double[] myz = hyz ? new double[]{1, 0, 0, 0, b00, b10, 0, b01, b11} : diag(1, 1, 1);
    double[] mzx = hzx ? new double[]{c00, 0, c10, 0, 1, 0, c01, 0, c11} : diag(1, 1, 1);
    return new double[][]{mul(mzx, mul(myz, mxy)), new double[]{a20 + c20, a21 + b20, b21 + c21}};
  }

  private static double[] inv3(double[] m) {
    double d = det(m);
    if (MathLib.fabs(d) < 1.0e-12)
      return null;
    double id = 1.0 / d;
    return new double[]{
        (m[4] * m[8] - m[5] * m[7]) * id, (m[2] * m[7] - m[1] * m[8]) * id, (m[1] * m[5] - m[2] * m[4]) * id,
        (m[5] * m[6] - m[3] * m[8]) * id, (m[0] * m[8] - m[2] * m[6]) * id, (m[2] * m[3] - m[0] * m[5]) * id,
        (m[3] * m[7] - m[4] * m[6]) * id, (m[1] * m[6] - m[0] * m[7]) * id, (m[0] * m[4] - m[1] * m[3]) * id};
  }

  /** index of the remembered output matching (x, y, z), or -1 */
  private int chainLookup(double x, double y, double z) {
    if (_memO == null)
      return -1;
    for (int i = 0; i < _memN; i++) {
      int j = (_memHead - 1 - i + CHAIN_MEMORY) % CHAIN_MEMORY;
      double ox = _memO[j * 3], oy = _memO[j * 3 + 1], oz = _memO[j * 3 + 2];
      double tol = 1.0e-9 * (1.0 + MathLib.fabs(ox) + MathLib.fabs(oy) + MathLib.fabs(oz));
      if (MathLib.fabs(x - ox) + MathLib.fabs(y - oy) + MathLib.fabs(z - oz) <= tol)
        return j;
    }
    return -1;
  }

  private void chainStore(double ox, double oy, double oz, double wx, double wy) {
    int j = _memHead;
    _memO[j * 3] = ox;
    _memO[j * 3 + 1] = oy;
    _memO[j * 3 + 2] = oz;
    _memW[j * 2] = wx;
    _memW[j * 2 + 1] = wy;
    _memHead = (_memHead + 1) % CHAIN_MEMORY;
    if (_memN < CHAIN_MEMORY)
      _memN++;
  }

  private void initChain(XForm pXForm) {
    _memO = new double[CHAIN_MEMORY * 3];
    _memW = new double[CHAIN_MEMORY * 2];
    _memN = 0;
    _memHead = 0;
    _affL = null;
    _affT = null;
    _affInv = null;
    _postInv = null;
    _postT = null;
    _postL = null;
    if (pXForm == null)
      return;
    double[][] a = xformAffine(pXForm, false);
    if (a != null) {
      _affL = a[0];
      _affT = a[1];
      _affInv = inv3(a[0]);
      if (_affInv == null) {   // singular affine: the previous point cannot be recovered
        _affL = null;
        _affT = null;
      }
    }
    double[][] pa = xformAffine(pXForm, true);
    if (pa != null) {
      _postL = pa[0];
      _postInv = inv3(pa[0]);
      _postT = pa[1];
    }
  }

  private void initBoost() {
    _boostOn = (boost != 0.0) || (boost_twist != 0.0);
    _bScale = MathLib.exp(boost);
    double tw = boost_twist * MathLib.M_PI / 180.0;
    _bTwC = MathLib.cos(tw);
    _bTwS = MathLib.sin(tw);
    double ti = boost_tilt * MathLib.M_PI / 180.0;
    _bTiltC = MathLib.cos(ti);
    _bTiltS = MathLib.sin(ti);
  }

  /** tile-edge geometry for groups 0-13 */
  private void initEdges(double ax, double ay, double az, double bx, double by, double bz, double cx, double cy, double cz) {
    _sideN = null;
    _edgeNormals = null;
    if (_foldMode != FOLD_DIRICHLET) {
      // Schwarz triangle sides AB, AC, BC with inward normals; a side is a tile edge unless the
      // Wythoff point lies on it (its opposite weight is zero)
      _sideN = new double[3][];
      _sideE1 = new double[][]{{ax, ay, az}, {ax, ay, az}, {bx, by, bz}};
      _sideE2 = new double[][]{{bx, by, bz}, {cx, cy, cz}, {cx, cy, cz}};
      if (_foldMode == FOLD_POLYHEDRAL) {
        _sideN[0] = new double[]{0, 1, 0};
        _sideN[1] = new double[]{1, 0, 0};
        _sideN[2] = new double[]{_nx, _ny, _nz};
      } else {
        _sideN[0] = new double[]{0, 1, 0};
        _sideN[1] = new double[]{MathLib.sin(_wedge), -MathLib.cos(_wedge), 0};
        _sideN[2] = new double[]{0, 0, 1};
      }
      boolean all = (edge_mode == EDGE_MIRRORS);
      _sideOn = new boolean[]{all || !weightZero(wythoff_c), all || !weightZero(wythoff_b), all || !weightZero(wythoff_a)};
      return;
    }
    if (edge_mode == EDGE_MIRRORS) {
      // every reflection in the group: det -1 and trace +1, normal from (I - g) = 2 n n^T
      double[][] tmp = new double[_size][];
      int m = 0;
      for (int k = 0; k < _size; k++) {
        double[] g = _elems[k];
        if (!_odd[k] || MathLib.fabs(g[0] + g[4] + g[8] - 1.0) > 1.0e-6)
          continue;
        double[] n = null;
        double bestL = 0;
        for (int col = 0; col < 3; col++) {
          double vx = (col == 0 ? 1 : 0) - g[col], vy = (col == 1 ? 1 : 0) - g[3 + col], vz = (col == 2 ? 1 : 0) - g[6 + col];
          double l = MathLib.sqrt(vx * vx + vy * vy + vz * vz);
          if (l > bestL) {
            bestL = l;
            n = new double[]{vx / l, vy / l, vz / l};
          }
        }
        boolean dup = false;
        for (int j = 0; j < m; j++) {
          double d = n[0] * tmp[j][0] + n[1] * tmp[j][1] + n[2] * tmp[j][2];
          if (MathLib.fabs(MathLib.fabs(d) - 1.0) < 1.0e-9) {
            dup = true;
            break;
          }
        }
        if (!dup)
          tmp[m++] = n;
      }
      if (m > 0) {
        _edgeNormals = new double[m][];
        for (int j = 0; j < m; j++)
          _edgeNormals[j] = tmp[j];
        _edgeAbs = true;
        return;
      }
      // chiral group: no mirrors, fall through to tile edges
    }
    // bisector planes between U and every other orbit point (signed: >= 0 inside U's cell)
    double[][] orbit = distinctOrbit(false);
    if (orbit.length < 2)
      return;
    _edgeNormals = new double[orbit.length - 1][];
    for (int i = 1; i < orbit.length; i++) {
      double nx = _ux - orbit[i][0], ny = _uy - orbit[i][1], nz = _uz - orbit[i][2];
      double l = MathLib.sqrt(nx * nx + ny * ny + nz * nz);
      _edgeNormals[i - 1] = new double[]{nx / l, ny / l, nz / l};
    }
    _edgeAbs = false;
  }

  /** (p,q,r) triangle in the plane: A at the origin with angle pi/p between the x axis and the line at angle pi/p */
  private void initTriangle() {
    int p = (order < 2) ? 2 : order;
    double alpha = MathLib.M_PI / p, beta = MathLib.M_PI / tri_q, gamma = MathLib.M_PI / tri_r;
    double sum = 1.0 / p + 1.0 / tri_q + 1.0 / tri_r;
    _tgAlpha = alpha;
    _tgSinA = MathLib.sin(alpha);
    _tgCosA = MathLib.cos(alpha);
    double rc;
    if (MathLib.fabs(sum - 1.0) < 1.0e-12) {
      _tgGeom = GEOM_EUCLIDEAN;
      _tgBx = 1.0;
      rc = MathLib.sin(beta) / MathLib.sin(gamma);   // law of sines with |AB| = 1
    } else {
      // law of cosines (angles -> sides) for the sides AB (opposite C) and AC (opposite B)
      double kAB = (MathLib.cos(gamma) + MathLib.cos(alpha) * MathLib.cos(beta)) / (MathLib.sin(alpha) * MathLib.sin(beta));
      double kAC = (MathLib.cos(beta) + MathLib.cos(alpha) * MathLib.cos(gamma)) / (MathLib.sin(alpha) * MathLib.sin(gamma));
      if (sum > 1.0) {
        // spherical: cos(side) = k; stereographic radius tan(side / 2)
        _tgGeom = GEOM_SPHERICAL;
        _tgBx = MathLib.sqrt((1.0 - kAB) / (1.0 + kAB));
        rc = MathLib.sqrt((1.0 - kAC) / (1.0 + kAC));
      } else {
        // hyperbolic: cosh(side) = k; Poincare-disk radius tanh(side / 2)
        _tgGeom = GEOM_HYPERBOLIC;
        _tgBx = MathLib.sqrt((kAB - 1.0) / (kAB + 1.0));
        rc = MathLib.sqrt((kAC - 1.0) / (kAC + 1.0));
      }
    }
    _tgCx = rc * _tgCosA;
    _tgCy = rc * _tgSinA;
    if (_tgGeom == GEOM_EUCLIDEAN) {
      double dx = _tgCx - _tgBx, dy = _tgCy;
      double l = MathLib.sqrt(dx * dx + dy * dy);
      _tgNx = dy / l;
      _tgNy = -dx / l;
      if (_tgNx * _tgBx < 0) {
        _tgNx = -_tgNx;
        _tgNy = -_tgNy;
      }
    } else {
      // circle through B and C: orthogonal to the unit circle (hyperbolic, B.o = (|B|^2+1)/2) or a
      // great circle (spherical, B.o = (|B|^2-1)/2)
      double sg = (_tgGeom == GEOM_HYPERBOLIC) ? 1.0 : -1.0;
      _tgOx = (_tgBx * _tgBx + sg) / (2.0 * _tgBx);
      _tgOy = ((rc * rc + sg) / 2.0 - _tgCx * _tgOx) / _tgCy;
      _tgR2 = _tgOx * _tgOx + _tgOy * _tgOy - sg;
      _tgR = MathLib.sqrt(_tgR2);
    }
    // Wythoff point
    double wa = wythoff_a, wb = wythoff_b, wc = wythoff_c;
    double ws = wa + wb + wc;
    if (MathLib.fabs(ws) < 1.0e-12) {
      wa = wb = wc = 1.0;
      ws = 3.0;
    }
    double[] u = new double[]{(wb * _tgBx + wc * _tgCx) / ws, (wc * _tgCy) / ws};
    if (weightZero(wythoff_a) || !insideThird(u[0], u[1]))
      projectThird(u);
    _tgUx = u[0];
    _tgUy = u[1];
    _tgMaxDist = MathLib.max(MathLib.sqrt(_tgUx * _tgUx + _tgUy * _tgUy),
        MathLib.max(MathLib.sqrt(sq(_tgUx - _tgBx) + sq(_tgUy)), MathLib.sqrt(sq(_tgUx - _tgCx) + sq(_tgUy - _tgCy))));
    if (_tgMaxDist < EPS)
      _tgMaxDist = 1.0;
    boolean all = (edge_mode == EDGE_MIRRORS);
    _edgeAB = all || !weightZero(wythoff_c);
    _edgeAC = all || !weightZero(wythoff_b);
    _edgeBC = all || !weightZero(wythoff_a);
    // boost: hyperbolic translation tanh(d/2), spherical rotation tan(d/2), Euclidean shift d
    double bt;
    if (_tgGeom == GEOM_HYPERBOLIC)
      bt = (MathLib.exp(boost) - 1.0) / (MathLib.exp(boost) + 1.0);
    else if (_tgGeom == GEOM_SPHERICAL)
      bt = MathLib.sin(limitVal(boost, -3.1, 3.1) * 0.5) / MathLib.cos(limitVal(boost, -3.1, 3.1) * 0.5);
    else
      bt = boost;
    _tgBoostX = bt * _bTiltC;
    _tgBoostY = bt * _bTiltS;
    double rz = rot_z * MathLib.M_PI / 180.0;
    _tgRotC = MathLib.cos(rz);
    _tgRotS = MathLib.sin(rz);
    initTriangleColour();
    // mark as ready (transform checks _elems for groups 0-13 only)
    _elems = new double[][]{diag(1, 1, 1)};
    _size = 1;
  }

  private static double sq(double v) {
    return v * v;
  }

  /** true if (x, y) is on the triangle's side of the third mirror */
  private boolean insideThird(double x, double y) {
    if (_tgGeom == GEOM_EUCLIDEAN)
      return (x - _tgBx) * _tgNx + y * _tgNy <= 1.0e-15;
    double d2 = sq(x - _tgOx) + sq(y - _tgOy);
    return (_tgGeom == GEOM_HYPERBOLIC) ? d2 >= _tgR2 - 1.0e-15 : d2 <= _tgR2 + 1.0e-15;
  }

  /** moves z onto the third mirror */
  private void projectThird(double[] z) {
    if (_tgGeom == GEOM_EUCLIDEAN) {
      double sd = (z[0] - _tgBx) * _tgNx + z[1] * _tgNy;
      z[0] -= sd * _tgNx;
      z[1] -= sd * _tgNy;
    } else {
      double dx = z[0] - _tgOx, dy = z[1] - _tgOy;
      double l = MathLib.sqrt(dx * dx + dy * dy);
      if (l > 1.0e-15) {
        z[0] = _tgOx + _tgR * dx / l;
        z[1] = _tgOy + _tgR * dy / l;
      }
    }
  }

  /** reflection number g (0: x axis, 1: line at angle pi/p, 2: third mirror) applied to z */
  private void reflectTri(double[] z, int g) {
    if (g == 0) {
      z[1] = -z[1];
    } else if (g == 1) {
      double c2 = _tgCosA * _tgCosA - _tgSinA * _tgSinA, s2 = 2.0 * _tgSinA * _tgCosA;
      double x = c2 * z[0] + s2 * z[1];
      z[1] = s2 * z[0] - c2 * z[1];
      z[0] = x;
    } else if (_tgGeom == GEOM_EUCLIDEAN) {
      double sd = (z[0] - _tgBx) * _tgNx + z[1] * _tgNy;
      z[0] -= 2.0 * sd * _tgNx;
      z[1] -= 2.0 * sd * _tgNy;
    } else {
      double dx = z[0] - _tgOx, dy = z[1] - _tgOy;
      double d2 = dx * dx + dy * dy;
      if (d2 < 1.0e-300)
        return;
      double f = _tgR2 / d2;
      z[0] = _tgOx + dx * f;
      z[1] = _tgOy + dy * f;
    }
  }

  /** folds z into the triangle; returns the number of reflections used */
  private int foldTri(double[] z) {
    int count = 0;
    for (int i = 0; i < MAX_TRI_FOLD; i++) {
      boolean changed = false;
      if (z[1] < 0.0) {
        z[1] = -z[1];
        changed = true;
        count++;
      }
      // beyond the line at angle pi/p (inside the upper half plane)?
      if (z[0] * _tgSinA - z[1] * _tgCosA < 0.0) {
        reflectTri(z, 1);
        changed = true;
        count++;
      }
      if (!insideThird(z[0], z[1])) {
        reflectTri(z, 2);
        changed = true;
        count++;
      }
      if (!changed)
        break;
    }
    return count;
  }

  private void initChamberColour(double ax, double ay, double az, double bx, double by, double bz, double cx, double cy, double cz) {
    _vA = new double[]{ax, ay, az};
    _vB = new double[]{bx, by, bz};
    _vC = new double[]{cx, cy, cz};
    _dUA = MathLib.max(1.0e-9, ax * _ux + ay * _uy + az * _uz);
    _dUB = MathLib.max(1.0e-9, bx * _ux + by * _uy + bz * _uz);
    _dUC = MathLib.max(1.0e-9, cx * _ux + cy * _uy + cz * _uz);
    _aUA = accurateAngle(ax, ay, az);
    _aUB = accurateAngle(bx, by, bz);
    _aUC = accurateAngle(cx, cy, cz);
    // tangent frame at U, first axis toward A (or B if U sits on A)
    double[] t = _vA;
    double d = t[0] * _ux + t[1] * _uy + t[2] * _uz;
    double ex = t[0] - d * _ux, ey = t[1] - d * _uy, ez = t[2] - d * _uz;
    double l = MathLib.sqrt(ex * ex + ey * ey + ez * ez);
    if (l < 1.0e-9) {
      t = _vB;
      d = t[0] * _ux + t[1] * _uy + t[2] * _uz;
      ex = t[0] - d * _ux;
      ey = t[1] - d * _uy;
      ez = t[2] - d * _uz;
      l = MathLib.sqrt(ex * ex + ey * ey + ez * ez);
    }
    if (l < 1.0e-9) {
      ex = 1;
      ey = 0;
      ez = 0;
      l = 1;
    }
    _tanE1 = new double[]{ex / l, ey / l, ez / l};
    _tanE2 = new double[]{_uy * _tanE1[2] - _uz * _tanE1[1], _uz * _tanE1[0] - _ux * _tanE1[2], _ux * _tanE1[1] - _uy * _tanE1[0]};
    // chiral-pair key: an element and the same element times a fixed reflection share a key
    _rotKey = null;
    if (direct_color == DC_CHIRAL) {
      _rotKey = new int[_size];
      int s0 = -1;
      for (int i = 0; i < _size && s0 < 0; i++)
        if (_odd[i])
          s0 = i;
      int cnt = 0;
      for (int i = 0; i < _size; i++) {
        if (s0 < 0 || !_odd[i]) {
          _rotKey[i] = i;
          continue;
        }
        double[] gs = mul(_elems[i], _elems[s0]);
        int key = i;
        for (int k = 0; k < _size; k++) {
          if (same(gs, _elems[k])) {
            key = k;
            break;
          }
        }
        _rotKey[i] = key;
      }
      // re-number keys densely so the hues spread evenly
      int[] dense = new int[_size];
      for (int i = 0; i < _size; i++)
        dense[i] = -1;
      for (int i = 0; i < _size; i++) {
        int k = _rotKey[i];
        if (dense[k] < 0)
          dense[k] = cnt++;
        _rotKey[i] = dense[k];
      }
    }
  }

  /** angle between U and (x, y, z), accurate near 0 */
  private double accurateAngle(double x, double y, double z) {
    double cx = _uy * z - _uz * y, cy = _uz * x - _ux * z, cz = _ux * y - _uy * x;
    return MathLib.atan2(MathLib.sqrt(cx * cx + cy * cy + cz * cz), _ux * x + _uy * y + _uz * z);
  }

  /** Dirichlet groups: folds v (in place) into the chamber of the parent reflection group */
  private void foldParent(double[] v) {
    if (_parentAxial) {
      double rr = MathLib.sqrt(v[0] * v[0] + v[1] * v[1]);
      double lon = MathLib.atan2(v[1], v[0]);
      double w2 = 2.0 * _wedge;
      double tt = lon - w2 * MathLib.floor(lon / w2);
      if (tt > _wedge)
        tt = w2 - tt;
      v[0] = rr * MathLib.cos(tt);
      v[1] = rr * MathLib.sin(tt);
      v[2] = MathLib.fabs(v[2]);
    } else {
      for (int i = 0; i < MAX_FOLD_ITER; i++) {
        boolean changed = false;
        if (v[0] < 0.0) {
          v[0] = -v[0];
          changed = true;
        }
        if (v[1] < 0.0) {
          v[1] = -v[1];
          changed = true;
        }
        double d = v[0] * _nx + v[1] * _ny + v[2] * _nz;
        if (d < 0.0) {
          d *= 2.0;
          v[0] -= d * _nx;
          v[1] -= d * _ny;
          v[2] -= d * _nz;
          changed = true;
        }
        if (!changed)
          break;
      }
    }
  }

  /** Wythoff face type of a chamber point: 0 = face around A, 1 = around B, 2 = around C */
  private int faceClass(double[] c) {
    double fa = (c[0] * _vA[0] + c[1] * _vA[1] + c[2] * _vA[2]) / _dUA;
    double fb = (c[0] * _vB[0] + c[1] * _vB[1] + c[2] * _vB[2]) / _dUB;
    double fc = (c[0] * _vC[0] + c[1] * _vC[1] + c[2] * _vC[2]) / _dUC;
    if (fa >= fb && fa >= fc)
      return 0;
    return (fb >= fc) ? 1 : 2;
  }

  /** 0 at the centre of the chamber point's Wythoff face, 1 at the face's corners */
  private double faceRadial(double[] c, int cls) {
    double[] v = (cls == 0) ? _vA : (cls == 1) ? _vB : _vC;
    double den = (cls == 0) ? _aUA : (cls == 1) ? _aUB : _aUC;
    if (den < 1.0e-9)
      return 0.0;
    // atan2(|c x v|, c . v): accurate near 0, unlike acos
    double cx = c[1] * v[2] - c[2] * v[1], cy = c[2] * v[0] - c[0] * v[2], cz = c[0] * v[1] - c[1] * v[0];
    double d = MathLib.atan2(MathLib.sqrt(cx * cx + cy * cy + cz * cz), c[0] * v[0] + c[1] * v[1] + c[2] * v[2]);
    return d / den;
  }

  /** applies dc_scale, dc_offset, dc_wrap and dc_blend */
  private double finishColour(double c, double incoming, boolean cyclic) {
    if (dc_scale == 1.0 && dc_offset == 0.0 && dc_wrap == WRAP_AUTO && dc_blend == 1.0 && direct_color <= DC_EDGE)
      return c;  // v1.4 behaviour, unchanged
    c = c * dc_scale + dc_offset;
    int wrap = (dc_wrap == WRAP_AUTO) ? (cyclic ? WRAP_CYCLE : WRAP_CLAMP) : dc_wrap;
    if (wrap == WRAP_CYCLE) {
      c = frac(c);
    } else if (wrap == WRAP_MIRROR) {
      double t = frac(c * 0.5) * 2.0;
      c = (t > 1.0) ? 2.0 - t : t;
    } else {
      c = limitVal(c, 0.0, 1.0);
    }
    if (dc_blend != 1.0)
      c = limitVal(incoming + dc_blend * (c - incoming), 0.0, 1.0);
    return c;
  }

  private static boolean cyclicMode(int mode) {
    return mode == DC_TILE || mode == DC_CHIRAL || mode == DC_TILE_SHIFT || mode == DC_LONGITUDE || mode == DC_WYTHOFF_ANGLE;
  }

  private static double tileHash(double ux, double uy) {
    double hx = MathLib.floor(ux * 1.0e5 + 0.5), hy = MathLib.floor(uy * 1.0e5 + 0.5);
    return frac(MathLib.sin(hx * 12.9898 + hy * 78.233) * 43758.5453);
  }

  // --- group 14 colouring geometry ---

  private double tgCoshD(double px, double py, double qx, double qy) {
    double d2 = sq(px - qx) + sq(py - qy);
    return 1.0 + 2.0 * d2 / ((1.0 - px * px - py * py) * (1.0 - qx * qx - qy * qy));
  }

  private static double tgCosD(double px, double py, double qx, double qy) {
    double rp = px * px + py * py, rq = qx * qx + qy * qy;
    double dp = 1.0 + rp, dq = 1.0 + rq;
    return (4.0 * (px * qx + py * qy) + (rp - 1.0) * (rq - 1.0)) / (dp * dq);
  }

  /** geodesic distance in the triangle group's geometry */
  private double tgDist(double px, double py, double qx, double qy) {
    if (_tgGeom == GEOM_HYPERBOLIC) {
      double c = tgCoshD(px, py, qx, qy);
      return MathLib.log(c + MathLib.sqrt(MathLib.max(0.0, c * c - 1.0)));
    }
    if (_tgGeom == GEOM_SPHERICAL)
      return MathLib.acos(limitVal(tgCosD(px, py, qx, qy), -1.0, 1.0));
    return MathLib.sqrt(sq(px - qx) + sq(py - qy));
  }

  /** face-class score of q for vertex (vx, vy) (smaller wins): the region boundaries are the geodesics from U perpendicular to the sides */
  private double tgScore(double qx, double qy, double vx, double vy, double norm) {
    if (_tgGeom == GEOM_HYPERBOLIC)
      return tgCoshD(qx, qy, vx, vy) / norm;
    if (_tgGeom == GEOM_SPHERICAL)
      return -tgCosD(qx, qy, vx, vy) / norm;
    return sq(qx - vx) + sq(qy - vy) - norm;
  }

  private void initTriangleColour() {
    if (_tgGeom == GEOM_HYPERBOLIC) {
      _tgSA = tgCoshD(_tgUx, _tgUy, 0, 0);
      _tgSB = tgCoshD(_tgUx, _tgUy, _tgBx, 0);
      _tgSC = tgCoshD(_tgUx, _tgUy, _tgCx, _tgCy);
    } else if (_tgGeom == GEOM_SPHERICAL) {
      _tgSA = MathLib.max(1.0e-9, tgCosD(_tgUx, _tgUy, 0, 0));
      _tgSB = MathLib.max(1.0e-9, tgCosD(_tgUx, _tgUy, _tgBx, 0));
      _tgSC = MathLib.max(1.0e-9, tgCosD(_tgUx, _tgUy, _tgCx, _tgCy));
    } else {
      _tgSA = sq(_tgUx) + sq(_tgUy);
      _tgSB = sq(_tgUx - _tgBx) + sq(_tgUy);
      _tgSC = sq(_tgUx - _tgCx) + sq(_tgUy - _tgCy);
    }
    _tgDA = tgDist(_tgUx, _tgUy, 0, 0);
    _tgDB = tgDist(_tgUx, _tgUy, _tgBx, 0);
    _tgDC = tgDist(_tgUx, _tgUy, _tgCx, _tgCy);
  }

  private int tgFaceClass(double qx, double qy) {
    double sa = tgScore(qx, qy, 0, 0, _tgSA);
    double sb = tgScore(qx, qy, _tgBx, 0, _tgSB);
    double sc = tgScore(qx, qy, _tgCx, _tgCy, _tgSC);
    if (sa <= sb && sa <= sc)
      return 0;
    return (sb <= sc) ? 1 : 2;
  }

  private double tgFaceRadial(double qx, double qy, int cls) {
    double vx = (cls == 0) ? 0 : (cls == 1) ? _tgBx : _tgCx;
    double vy = (cls == 2) ? _tgCy : 0;
    double den = (cls == 0) ? _tgDA : (cls == 1) ? _tgDB : _tgDC;
    if (den < 1.0e-12)
      return 0.0;
    return tgDist(qx, qy, vx, vy) / den;
  }

  @Override
  public void transform(FlameTransformationContext pContext, XForm pXForm, XYZPoint pAffineTP, XYZPoint pVarTP, double pAmount) {
    if (group == GROUP_TRIANGLE) {
      transformTriangle(pContext, pAffineTP, pVarTP, pAmount);
      return;
    }
    if (_elems == null)
      return;

    double px, py, pz;
    double rBase;
    if (projection == PROJ_SPHERE_CHAIN && input_3d == 0) {
      // 1g. sphere chain: recover this transform's own previous output, which lies on the sphere
      double ax = pAffineTP.x, ay = pAffineTP.y, az = pAffineTP.z;
      double fx = ax, fy = ay;
      double qx0 = ax, qy0 = ay, qz0 = az;
      boolean ok = true;
      if (_affL != null) {
        double tx = qx0 - _affT[0], ty = qy0 - _affT[1], tz = qz0 - _affT[2];
        qx0 = _affInv[0] * tx + _affInv[1] * ty + _affInv[2] * tz;
        qy0 = _affInv[3] * tx + _affInv[4] * ty + _affInv[5] * tz;
        qz0 = _affInv[6] * tx + _affInv[7] * ty + _affInv[8] * tz;
      }
      if (_postT != null) {
        if (_postInv == null) {
          ok = false;
        } else {
          double tx = qx0 - _postT[0], ty = qy0 - _postT[1], tz = qz0 - _postT[2];
          double nx = _postInv[0] * tx + _postInv[1] * ty + _postInv[2] * tz;
          double ny = _postInv[3] * tx + _postInv[4] * ty + _postInv[5] * tz;
          double nz = _postInv[6] * tx + _postInv[7] * ty + _postInv[8] * tz;
          qx0 = nx;
          qy0 = ny;
          qz0 = nz;
        }
      }
      double sa = pAmount * radius;
      boolean have = false;
      double wx = 0.0, wy = 0.0;
      if (ok) {
        // our own recent output? its projection-0 plane position is remembered exactly
        int hit = chainLookup(qx0, qy0, qz0);
        if (hit >= 0) {
          wx = _memW[hit * 2];
          wy = _memW[hit * 2 + 1];
          have = true;
        } else if (MathLib.fabs(sa) > EPS) {
          // not in memory (e.g. after a chain restart): a point exactly on the sphere is still ours
          double dx = qx0 / sa, dy = qy0 / sa, dz = qz0 / sa;
          double len = MathLib.sqrt(dx * dx + dy * dy + dz * dz);
          if (MathLib.fabs(len - 1.0) < 1.0e-7) {
            double k = 1.0 - dz / len;
            if (k < 1.0e-12)
              k = 1.0e-12;
            wx = sa * dx / len / k;
            wy = sa * dy / len / k;
            have = true;
          }
        }
      }
      {
        if (have) {
          // back through this transform's post affine and affine, as projection 0's state would go
          if (_postL != null) {
            // projection 0's state is the post-affine image of its plane output
            double nx = _postL[0] * wx + _postL[1] * wy + _postT[0];
            double ny = _postL[3] * wx + _postL[4] * wy + _postT[1];
            wx = nx;
            wy = ny;
          }
          if (_affL != null) {
            fx = _affL[0] * wx + _affL[1] * wy + _affT[0];
            fy = _affL[3] * wx + _affL[4] * wy + _affT[1];
          } else {
            fx = wx;
            fy = wy;
          }
        }
      }
      double u = fx / _liftR;
      double v = fy / _liftR;
      double r2 = u * u + v * v;
      double den = 1.0 + r2;
      px = 2.0 * u / den;
      py = 2.0 * v / den;
      pz = (r2 - 1.0) / den;
      rBase = 1.0;
    } else if (input_3d != 0) {
      // 1a. direction and distance of the full 3D input
      double ix = pAffineTP.x, iy = pAffineTP.y, iz = pAffineTP.z;
      double len = MathLib.sqrt(ix * ix + iy * iy + iz * iz);
      if (len < EPS)
        return;
      px = ix / len;
      py = iy / len;
      pz = iz / len;
      rBase = len;
    } else if (_liftChart == PROJ_3D) {
      // 1c. matched lift for projection 4: direction of the 3D point (back onto the sphere)
      double ix = pAffineTP.x, iy = pAffineTP.y, iz = pAffineTP.z;
      double len = MathLib.sqrt(ix * ix + iy * iy + iz * iz);
      if (len < EPS) {
        px = 0;
        py = 0;
        pz = -1;
      } else {
        px = ix / len;
        py = iy / len;
        pz = iz / len;
      }
      rBase = 1.0;
    } else if (_liftChart == PROJ_LAMBERT) {
      // 1d. inverse Lambert equal-area: rho = sqrt((1 + z) / 2) on the unit disk
      double u = pAffineTP.x / _liftR, v = pAffineTP.y / _liftR;
      double rho = MathLib.sqrt(u * u + v * v);
      double rc = (rho > 1.0) ? 1.0 : rho;
      pz = 2.0 * rc * rc - 1.0;
      double sxy = MathLib.sqrt(MathLib.max(0.0, 1.0 - pz * pz));
      if (rho < EPS) {
        px = 0;
        py = 0;
      } else {
        px = sxy * u / rho;
        py = sxy * v / rho;
      }
      rBase = 1.0;
    } else if (_liftChart == PROJ_ORTHOGRAPHIC) {
      // 1e. inverse orthographic onto the visible (front, z <= 0) half; outside the disk: the rim
      double u = pAffineTP.x / _liftR, v = pAffineTP.y / _liftR;
      double rho = MathLib.sqrt(u * u + v * v);
      if (rho <= 1.0) {
        px = u;
        py = v;
        pz = -MathLib.sqrt(MathLib.max(0.0, 1.0 - rho * rho));
      } else {
        px = u / rho;
        py = v / rho;
        pz = 0.0;
      }
      rBase = 1.0;
    } else if (_liftChart == PROJ_EQUIRECTANGULAR) {
      // 1f. inverse equirectangular
      double lon = pAffineTP.x / _liftR * MathLib.M_PI_2;
      double lat = limitVal(pAffineTP.y / _liftR * MathLib.M_PI_2, -MathLib.M_PI_2, MathLib.M_PI_2);
      double cl = MathLib.cos(lat);
      px = cl * MathLib.cos(lon);
      py = cl * MathLib.sin(lon);
      pz = MathLib.sin(lat);
      rBase = 1.0;
    } else {
      // 1b. lift onto the unit sphere (inverse stereographic, origin -> south pole)
      double u = pAffineTP.x / _liftR;
      double v = pAffineTP.y / _liftR;
      double r2 = u * u + v * v;
      double den = 1.0 + r2;
      px = 2.0 * u / den;
      py = 2.0 * v / den;
      pz = (r2 - 1.0) / den;
      rBase = 1.0;
    }

    // 2. orient: q = M p
    double[] m = _orient;
    double qx = m[0] * px + m[1] * py + m[2] * pz;
    double qy = m[3] * px + m[4] * py + m[5] * pz;
    double qz = m[6] * px + m[7] * py + m[8] * pz;

    // 3. fold into the fundamental domain
    if (_foldMode == FOLD_DIRICHLET) {
      int best = 0;
      double bestDot = -2.0;
      for (int k = 0; k < _size; k++) {
        double[] o = _orbitT[k];
        double d = qx * o[0] + qy * o[1] + qz * o[2];
        if (d > bestDot) {
          bestDot = d;
          best = k;
        }
      }
      double[] gb = _elems[best];
      double fx = gb[0] * qx + gb[1] * qy + gb[2] * qz;
      double fy = gb[3] * qx + gb[4] * qy + gb[5] * qz;
      double fz = gb[6] * qx + gb[7] * qy + gb[8] * qz;
      qx = fx;
      qy = fy;
      qz = fz;
    } else if (_foldMode == FOLD_DIHEDRAL) {
      double rr = MathLib.sqrt(qx * qx + qy * qy);
      double lon = MathLib.atan2(qy, qx);
      double w2 = 2.0 * _wedge;
      double tt = lon - w2 * MathLib.floor(lon / w2);
      if (tt > _wedge)
        tt = w2 - tt;
      qx = rr * MathLib.cos(tt);
      qy = rr * MathLib.sin(tt);
      qz = MathLib.fabs(qz);
    } else {
      for (int i = 0; i < _foldIter; i++) {
        boolean changed = false;
        if (qx < 0.0) {
          qx = -qx;
          changed = true;
        }
        if (qy < 0.0) {
          qy = -qy;
          changed = true;
        }
        double d = qx * _nx + qy * _ny + qz * _nz;
        if (d < 0.0) {
          d *= 2.0;
          qx -= d * _nx;
          qy -= d * _ny;
          qz -= d * _nz;
          changed = true;
        }
        if (!changed)
          break;
      }
    }

    double wDist = 0.0;
    if (direct_color == DC_WYTHOFF_DIST)
      wDist = angleTo(qx, qy, qz);
    // chamber point for the face-based colour modes (before snap / edges move the point)
    double[] cq = null;
    if (direct_color == DC_FACE_CLASS || direct_color == DC_FACE_RADIAL || direct_color == DC_FACE_BANDS || direct_color == DC_WYTHOFF_ANGLE) {
      cq = new double[]{qx, qy, qz};
      if (_foldMode == FOLD_DIRICHLET)
        foldParent(cq);
    }

    // 4. Wythoff snap
    if (snap != 0.0) {
      double sx = (1.0 - snap) * qx + snap * _ux;
      double sy = (1.0 - snap) * qy + snap * _uy;
      double sz = (1.0 - snap) * qz + snap * _uz;
      double sl = MathLib.sqrt(sx * sx + sy * sy + sz * sz);
      if (sl > EPS) {
        qx = sx / sl;
        qy = sy / sl;
        qz = sz / sl;
      }
    }

    // 4b. edges: pull toward the nearest tile edge (or mirror line)
    double eDist = 0.0;
    if (edges != 0.0 || direct_color == DC_EDGE) {
      double[] tq = nearestEdgePoint(qx, qy, qz);
      if (tq != null) {
        eDist = MathLib.acos(limitVal(qx * tq[0] + qy * tq[1] + qz * tq[2], -1.0, 1.0));
        if (edges != 0.0) {
          double ex = (1.0 - edges) * qx + edges * tq[0];
          double ey = (1.0 - edges) * qy + edges * tq[1];
          double ez = (1.0 - edges) * qz + edges * tq[2];
          double el = MathLib.sqrt(ex * ex + ey * ey + ez * ez);
          if (el > EPS) {
            qx = ex / el;
            qy = ey / el;
            qz = ez / el;
          }
        }
      }
    }

    // 5. radius of the shape in this direction (computed in the fundamental domain, so it
    //    inherits the full symmetry)
    double rShape = 1.0;
    if (facet != 0.0 && _planes != null) {
      // stellation layer: the (stellation+1)-th face plane met along the ray
      double dk = kthLargestDot(qx, qy, qz, stellation + 1);
      double floor = _faceDist / MAX_STELLATION_RADIUS;
      if (dk < floor)
        dk = floor;
      rShape *= 1.0 + facet * (_faceDist / dk - 1.0);
    } else if (facet != 0.0) {
      double dq = qx * _ux + qy * _uy + qz * _uz;
      if (_facetClosed) {
        // supporting plane may belong to the antipodal orbit: max over -orbit = -min over orbit
        double mn = 2.0;
        for (int k = 0; k < _size; k++) {
          double[] o = _orbitT[k];
          double d = qx * o[0] + qy * o[1] + qz * o[2];
          if (d < mn)
            mn = d;
        }
        if (-mn > dq)
          dq = -mn;
      }
      if (dq < _faceDist)
        dq = _faceDist;
      rShape *= 1.0 + facet * (_faceDist / dq - 1.0);
    }
    if (relief != 0.0) {
      double dn = angleTo(qx, qy, qz) / _maxDist;
      rShape *= 1.0 + relief * MathLib.cos(MathLib.M_PI * relief_freq * dn);
    }
    double depth = 0.0;  // 0 = outer surface, 1 = innermost
    if (thickness > 0.0) {
      if (layers > 0) {
        int k = (int) (pContext.random() * layers);
        if (k >= layers)
          k = layers - 1;
        depth = (layers > 1) ? (double) k / (double) (layers - 1) : 0.0;
        rShape *= 1.0 - thickness * depth;
      } else {
        // uniform density through the volume between radius (1 - thickness) and 1
        double rc = MathLib.pow(1.0 - pContext.random() * (1.0 - _shellCube), 1.0 / 3.0);
        depth = (1.0 - rc) / thickness;
        rShape *= rc;
      }
    }

    // 6. unfold by a uniformly random group element g
    int gi = 0;
    if (tiles == TILES_ALL) {
      gi = (int) (pContext.random() * _size);
      if (gi >= _size)
        gi = _size - 1;
    } else if (tiles == TILES_ROTATIONS) {
      int k = (int) (pContext.random() * _rotSize);
      if (k >= _rotSize)
        k = _rotSize - 1;
      gi = _rotIdx[k];
    }
    double[] g = _elems[gi];
    double gx = g[0] * qx + g[1] * qy + g[2] * qz;
    double gy = g[3] * qx + g[4] * qy + g[5] * qz;
    double gz = g[6] * qx + g[7] * qy + g[8] * qz;

    // 7. undo the orientation (M^T) so the symmetry axes, not the image, are rotated,
    //    then apply the view rotation
    double ox = m[0] * gx + m[3] * gy + m[6] * gz;
    double oy = m[1] * gx + m[4] * gy + m[7] * gz;
    double oz = m[2] * gx + m[5] * gy + m[8] * gz;
    double[] vw = _view;
    double x = vw[0] * ox + vw[1] * oy + vw[2] * oz;
    double y = vw[3] * ox + vw[4] * oy + vw[5] * oz;
    double z = vw[6] * ox + vw[7] * oy + vw[8] * oz;

    // 7b. Moebius boost: loxodromic flow between the two poles of the (tilted) boost axis
    if (_boostOn) {
      // rotate the boost axis onto z: R_y(-tilt)
      double bx1 = _bTiltC * x - _bTiltS * z;
      double bz1 = _bTiltS * x + _bTiltC * z;
      double k = 1.0 - bz1;
      if (k > EPS) {
        double wx = bx1 / k, wy = y / k;
        double sx = _bScale * (_bTwC * wx - _bTwS * wy);
        double sy = _bScale * (_bTwS * wx + _bTwC * wy);
        double r2 = sx * sx + sy * sy;
        bx1 = 2.0 * sx / (1.0 + r2);
        y = 2.0 * sy / (1.0 + r2);
        bz1 = (r2 - 1.0) / (r2 + 1.0);
      }
      // and back: R_y(tilt)
      x = _bTiltC * bx1 + _bTiltS * bz1;
      z = -_bTiltS * bx1 + _bTiltC * bz1;
    }

    // 8. loxodromic spin and depth twist around the view axis
    double twist = 0.0;
    if (spin != 0.0)
      twist += spin * MathLib.M_PI * z;
    if (depth_twist != 0.0)
      twist += depth_twist * depth * MathLib.M_PI / 180.0;
    if (twist != 0.0) {
      double sa = MathLib.sin(twist), ca = MathLib.cos(twist);
      double tx = ca * x - sa * y;
      y = sa * x + ca * y;
      x = tx;
    }

    // 9. project back
    double rTotal = rBase * rShape;
    double outX, outY, outZ = 0.0;
    boolean has3D = false;
    boolean hideBack = false;
    switch (projection) {
      case PROJ_LAMBERT: {
        double k = 1.0 - z;
        if (k < EPS) {
          pVarTP.doHide = true;
          return;
        }
        k = 0.5 * MathLib.sqrt(2.0 / k);
        outX = k * x;
        outY = k * y;
        break;
      }
      case PROJ_ORTHOGRAPHIC:
        // back half: hidden, but the point keeps its position so a non-final transform's chain continues
        hideBack = (z > 0.0) && (ortho_back == 0);
        outX = rTotal * x;
        outY = rTotal * y;
        break;
      case PROJ_EQUIRECTANGULAR:
        outX = MathLib.atan2(y, x) / MathLib.M_PI_2;
        outY = MathLib.asin(limitVal(z, -1.0, 1.0)) / MathLib.M_PI_2;
        break;
      case PROJ_3D:
        outX = rTotal * x;
        outY = rTotal * y;
        outZ = rTotal * z;
        has3D = true;
        break;
      case PROJ_SPHERE_CHAIN:
        // plotted like projection 4 (depth options shape the radius); the chain state is remembered below
        outX = rTotal * x;
        outY = rTotal * y;
        outZ = rTotal * z;
        has3D = true;
        break;
      case PROJ_STEREOGRAPHIC:
      default: {
        double k = 1.0 - z;
        if (k < EPS) {
          pVarTP.doHide = true;
          return;
        }
        outX = x / k;
        outY = y / k;
        break;
      }
    }

    double s = pAmount * radius;
    pVarTP.x += s * outX;
    pVarTP.y += s * outY;
    if (has3D)
      pVarTP.z += s * outZ;
    else if (pContext.isPreserveZCoordinate())
      pVarTP.z += pAmount * pAffineTP.z;
    // JWildfire carries doHide into the next iteration: always set it, never leave a stale true
    pVarTP.doHide = hideBack;
    if (projection == PROJ_SPHERE_CHAIN && input_3d == 0 && _memO != null) {
      // remember this output with the plane position projection 0 would have produced for it
      // (same arithmetic as the projection 0 branch: s * (x / (1 - z)))
      double k = 1.0 - z;
      if (k < 1.0e-12)
        k = 1.0e-12;
      chainStore(pVarTP.x, pVarTP.y, pVarTP.z, s * (x / k), s * (y / k));
    }

    // 10. direct color
    if (direct_color != DC_OFF) {
      double c;
      switch (direct_color) {
        case DC_TILE:
          c = frac(gi * GOLDEN + 0.5 * GOLDEN);
          break;
        case DC_PARITY:
          c = _odd[gi] ? 1.0 - pAffineTP.color : pAffineTP.color;
          break;
        case DC_WYTHOFF_DIST:
          c = limitVal(wDist / _maxDist, 0.0, 1.0);
          break;
        case DC_DEPTH:
          c = limitVal(rShape / (1.0 + MathLib.fabs(relief)), 0.0, 1.0);
          break;
        case DC_EDGE:
          c = limitVal(eDist / (0.5 * _maxDist), 0.0, 1.0);
          break;
        case DC_FACE_CLASS:
          c = 0.5 * faceClass(cq);
          break;
        case DC_FACE_RADIAL:
          c = limitVal(faceRadial(cq, faceClass(cq)), 0.0, 1.0);
          break;
        case DC_FACE_BANDS: {
          int cls = faceClass(cq);
          c = (cls + limitVal(faceRadial(cq, cls), 0.0, 1.0)) / 3.0;
          break;
        }
        case DC_CHIRAL:
          c = frac(((_rotKey != null) ? _rotKey[gi] : gi) * GOLDEN + 0.5 * GOLDEN);
          break;
        case DC_TILE_SHIFT:
          c = pAffineTP.color + frac(gi * GOLDEN + 0.5 * GOLDEN);
          break;
        case DC_LATITUDE:
          c = 0.5 * (limitVal(z, -1.0, 1.0) + 1.0);
          break;
        case DC_LONGITUDE:
          c = MathLib.atan2(y, x) / (2.0 * MathLib.M_PI) + 0.5;
          break;
        case DC_WYTHOFF_ANGLE:
          c = MathLib.atan2(cq[0] * _tanE2[0] + cq[1] * _tanE2[1] + cq[2] * _tanE2[2],
              cq[0] * _tanE1[0] + cq[1] * _tanE1[1] + cq[2] * _tanE1[2]) / (2.0 * MathLib.M_PI) + 0.5;
          break;
        default:
          c = pAffineTP.color;
          break;
      }
      pVarTP.color = finishColour(c, pAffineTP.color, cyclicMode(direct_color));
    }
  }

  /**
   * nearest point to q (a unit vector inside the fundamental domain) on a tile edge, or null if the
   * group has none. Mirror groups: the allowed Schwarz-triangle sides, clamped to the side segment.
   * Dirichlet groups: the bisector planes of U's cell, clamped to the cell (falls back to cell
   * vertices), or, in mirror mode, the nearest mirror plane.
   */
  private double[] nearestEdgePoint(double qx, double qy, double qz) {
    if (_sideN != null) {
      double[] best = null;
      double bestDot = -2.0;
      for (int i = 0; i < 3; i++) {
        if (!_sideOn[i])
          continue;
        double[] n = _sideN[i];
        double sd = qx * n[0] + qy * n[1] + qz * n[2];
        double px = qx - sd * n[0], py = qy - sd * n[1], pz = qz - sd * n[2];
        double l = MathLib.sqrt(px * px + py * py + pz * pz);
        double[] cand;
        boolean valid = l > EPS;
        if (valid) {
          px /= l;
          py /= l;
          pz /= l;
          for (int j = 0; j < 3 && valid; j++) {
            if (j == i)
              continue;
            double[] m = _sideN[j];
            if (px * m[0] + py * m[1] + pz * m[2] < -1.0e-12)
              valid = false;
          }
        }
        if (valid) {
          cand = new double[]{px, py, pz};
        } else {
          double[] e1 = _sideE1[i], e2 = _sideE2[i];
          cand = (qx * e1[0] + qy * e1[1] + qz * e1[2] >= qx * e2[0] + qy * e2[1] + qz * e2[2]) ? e1 : e2;
        }
        double d = qx * cand[0] + qy * cand[1] + qz * cand[2];
        if (d > bestDot) {
          bestDot = d;
          best = cand;
        }
      }
      return best;
    }
    if (_edgeNormals == null)
      return null;
    int m = _edgeNormals.length;
    if (_edgeAbs) {
      int bi = -1;
      double bs = 9.0;
      for (int k = 0; k < m; k++) {
        double[] n = _edgeNormals[k];
        double sd = MathLib.fabs(qx * n[0] + qy * n[1] + qz * n[2]);
        if (sd < bs) {
          bs = sd;
          bi = k;
        }
      }
      double[] n = _edgeNormals[bi];
      double sd = qx * n[0] + qy * n[1] + qz * n[2];
      double px = qx - sd * n[0], py = qy - sd * n[1], pz = qz - sd * n[2];
      double l = MathLib.sqrt(px * px + py * py + pz * pz);
      if (l < EPS)
        return null;
      return new double[]{px / l, py / l, pz / l};
    }
    // the four nearest bisector planes
    int K = (m < 4) ? m : 4;
    int[] idx = new int[K];
    double[] sv = new double[K];
    int filled = 0;
    for (int k = 0; k < m; k++) {
      double[] n = _edgeNormals[k];
      double sd = qx * n[0] + qy * n[1] + qz * n[2];
      if (filled < K || sd < sv[filled - 1]) {
        int pos = (filled < K) ? filled++ : K - 1;
        while (pos > 0 && sv[pos - 1] > sd) {
          sv[pos] = sv[pos - 1];
          idx[pos] = idx[pos - 1];
          pos--;
        }
        sv[pos] = sd;
        idx[pos] = k;
      }
    }
    double[] best = null;
    double bestDot = -2.0;
    for (int a = 0; a < filled; a++) {
      double[] n = _edgeNormals[idx[a]];
      double px = qx - sv[a] * n[0], py = qy - sv[a] * n[1], pz = qz - sv[a] * n[2];
      double l = MathLib.sqrt(px * px + py * py + pz * pz);
      if (l < EPS)
        continue;
      px /= l;
      py /= l;
      pz /= l;
      if (inCell(px, py, pz, idx[a], -1)) {
        double d = qx * px + qy * py + qz * pz;
        if (d > bestDot) {
          bestDot = d;
          best = new double[]{px, py, pz};
        }
      }
    }
    if (best != null)
      return best;
    // corner region: nearest cell vertex among the intersections of the nearest planes
    for (int a = 0; a < filled; a++) {
      for (int b = a + 1; b < filled; b++) {
        double[] n1 = _edgeNormals[idx[a]], n2 = _edgeNormals[idx[b]];
        double vx = n1[1] * n2[2] - n1[2] * n2[1], vy = n1[2] * n2[0] - n1[0] * n2[2], vz = n1[0] * n2[1] - n1[1] * n2[0];
        double l = MathLib.sqrt(vx * vx + vy * vy + vz * vz);
        if (l < EPS)
          continue;
        for (int sgn = 0; sgn < 2; sgn++) {
          double f = (sgn == 0 ? 1.0 : -1.0) / l;
          double px = vx * f, py = vy * f, pz = vz * f;
          if (inCell(px, py, pz, idx[a], idx[b])) {
            double d = qx * px + qy * py + qz * pz;
            if (d > bestDot) {
              bestDot = d;
              best = new double[]{px, py, pz};
            }
          }
        }
      }
    }
    return best;
  }

  /** p satisfies every bisector constraint of U's cell (planes skip1/skip2 are the ones p lies on) */
  private boolean inCell(double px, double py, double pz, int skip1, int skip2) {
    for (int k = 0; k < _edgeNormals.length; k++) {
      if (k == skip1 || k == skip2)
        continue;
      double[] n = _edgeNormals[k];
      if (px * n[0] + py * n[1] + pz * n[2] < -1.0e-9)
        return false;
    }
    return true;
  }

  /** the k-th largest dot product of q with the distinct face planes */
  private double kthLargestDot(double qx, double qy, double qz, int k) {
    int m = _planes.length;
    if (k > m)
      k = m;
    double[] top = new double[k];
    int filled = 0;
    for (int i = 0; i < m; i++) {
      double[] pl = _planes[i];
      double d = qx * pl[0] + qy * pl[1] + qz * pl[2];
      if (filled < k || d > top[filled - 1]) {
        int pos = (filled < k) ? filled++ : k - 1;
        while (pos > 0 && top[pos - 1] < d) {
          top[pos] = top[pos - 1];
          pos--;
        }
        top[pos] = d;
      }
    }
    return top[k - 1];
  }

  /** group 14: the (p,q,r) triangle group in the plane */
  private void transformTriangle(FlameTransformationContext pContext, XYZPoint pAffineTP, XYZPoint pVarTP, double pAmount) {
    double[] z = new double[]{pAffineTP.x / _liftR, pAffineTP.y / _liftR};
    if (_tgGeom == GEOM_HYPERBOLIC) {
      // points outside the disk are brought in by inversion in the unit circle
      double r2 = z[0] * z[0] + z[1] * z[1];
      if (r2 >= 1.0) {
        z[0] /= r2;
        z[1] /= r2;
        r2 = z[0] * z[0] + z[1] * z[1];
        if (r2 >= 1.0 - 1.0e-12) {
          double f = (1.0 - 1.0e-9) / MathLib.sqrt(r2);
          z[0] *= f;
          z[1] *= f;
        }
      }
    }
    foldTri(z);

    double wDist = MathLib.sqrt(sq(z[0] - _tgUx) + sq(z[1] - _tgUy));
    double fzx = z[0], fzy = z[1];   // folded point before snap / edges, for the face-based colours

    if (snap != 0.0) {
      z[0] += snap * (_tgUx - z[0]);
      z[1] += snap * (_tgUy - z[1]);
      foldTri(z);
    }

    double eDist = 0.0;
    if (edges != 0.0 || direct_color == DC_EDGE) {
      double[] e = nearestTriEdge(z[0], z[1]);
      if (e != null) {
        eDist = MathLib.sqrt(sq(e[0] - z[0]) + sq(e[1] - z[1]));
        z[0] += edges * (e[0] - z[0]);
        z[1] += edges * (e[1] - z[1]);
      }
    }

    // unfold by a random reflection word (no immediate repeats); u tracks the tile's Wythoff point
    double[] u = new double[]{_tgUx, _tgUy};
    // chiral pairs: the tile of (word * s0), s0 = the x-axis mirror, shares a key with the tile of word
    double[] u2 = (direct_color == DC_CHIRAL) ? new double[]{_tgUx, -_tgUy} : null;
    int len = 0;
    if (tiles != TILES_FUNDAMENTAL) {
      len = (int) (pContext.random() * (tri_depth + 1));
      if (len > tri_depth)
        len = tri_depth;
      if (tiles == TILES_ROTATIONS && (len & 1) == 1)
        len--;
    }
    int last = -1;
    for (int i = 0; i < len; i++) {
      int g;
      if (last < 0) {
        g = (int) (pContext.random() * 3.0);
        if (g > 2)
          g = 2;
      } else {
        // one of the two generators that differ from the last one (s_i s_i = identity)
        g = (int) (pContext.random() * 2.0);
        if (g > 1)
          g = 1;
        if (g >= last)
          g++;
      }
      reflectTri(z, g);
      reflectTri(u, g);
      if (u2 != null)
        reflectTri(u2, g);
      last = g;
    }

    // boost: move the viewpoint
    if (_tgBoostX != 0.0 || _tgBoostY != 0.0) {
      double tx = _tgBoostX, ty = _tgBoostY;
      if (_tgGeom == GEOM_EUCLIDEAN) {
        z[0] += tx;
        z[1] += ty;
      } else {
        // (z + t) / (1 +- conj(t) z)
        double sg = (_tgGeom == GEOM_HYPERBOLIC) ? 1.0 : -1.0;
        double nx = z[0] + tx, ny = z[1] + ty;
        double dx = 1.0 + sg * (tx * z[0] + ty * z[1]);
        double dy = sg * (tx * z[1] - ty * z[0]);
        double dd = dx * dx + dy * dy;
        if (dd > 1.0e-300) {
          z[0] = (nx * dx + ny * dy) / dd;
          z[1] = (ny * dx - nx * dy) / dd;
        }
      }
    }
    if (boost_twist != 0.0) {
      double x = _bTwC * z[0] - _bTwS * z[1];
      z[1] = _bTwS * z[0] + _bTwC * z[1];
      z[0] = x;
    }

    // hyperbolic model
    double ox = z[0], oy = z[1];
    if (_tgGeom == GEOM_HYPERBOLIC) {
      if (tri_model == MODEL_HALF_PLANE) {
        // w = i (1 + z) / (1 - z)
        double ax = 1.0 + z[0], ay = z[1], bx = 1.0 - z[0], by = -z[1];
        double bb = bx * bx + by * by;
        if (bb < 1.0e-300) {
          pVarTP.doHide = true;
          return;
        }
        double qx = (ax * bx + ay * by) / bb, qy = (ay * bx - ax * by) / bb;
        ox = -qy;
        oy = qx;
      } else if (tri_model == MODEL_KLEIN) {
        double f = 2.0 / (1.0 + z[0] * z[0] + z[1] * z[1]);
        ox = f * z[0];
        oy = f * z[1];
      }
    }
    double rx = _tgRotC * ox - _tgRotS * oy;
    double ry = _tgRotS * ox + _tgRotC * oy;
    double s = pAmount * radius;
    pVarTP.x += s * rx;
    pVarTP.y += s * ry;
    pVarTP.doHide = false;
    if (pContext.isPreserveZCoordinate())
      pVarTP.z += pAmount * pAffineTP.z;

    if (direct_color != DC_OFF) {
      double c;
      switch (direct_color) {
        case DC_TILE:
          c = tileHash(u[0], u[1]);
          break;
        case DC_PARITY:
          c = ((len & 1) == 1) ? 1.0 - pAffineTP.color : pAffineTP.color;
          break;
        case DC_WYTHOFF_DIST:
          c = limitVal(wDist / _tgMaxDist, 0.0, 1.0);
          break;
        case DC_DEPTH: {
          double ur = MathLib.sqrt(u[0] * u[0] + u[1] * u[1]);
          c = (_tgGeom == GEOM_HYPERBOLIC) ? limitVal(ur, 0.0, 1.0) : MathLib.atan2(ur, 1.0) / MathLib.M_PI_2;
          break;
        }
        case DC_EDGE:
          c = limitVal(eDist / (0.5 * _tgMaxDist), 0.0, 1.0);
          break;
        case DC_FACE_CLASS:
          c = 0.5 * tgFaceClass(fzx, fzy);
          break;
        case DC_FACE_RADIAL:
          c = limitVal(tgFaceRadial(fzx, fzy, tgFaceClass(fzx, fzy)), 0.0, 1.0);
          break;
        case DC_FACE_BANDS: {
          int cls = tgFaceClass(fzx, fzy);
          c = (cls + limitVal(tgFaceRadial(fzx, fzy, cls), 0.0, 1.0)) / 3.0;
          break;
        }
        case DC_CHIRAL:
          c = ((len & 1) == 1) ? tileHash(u2[0], u2[1]) : tileHash(u[0], u[1]);
          break;
        case DC_TILE_SHIFT:
          c = pAffineTP.color + tileHash(u[0], u[1]);
          break;
        case DC_LATITUDE: {
          double zr = MathLib.sqrt(z[0] * z[0] + z[1] * z[1]);
          c = (_tgGeom == GEOM_HYPERBOLIC) ? limitVal(zr, 0.0, 1.0) : MathLib.atan2(zr, 1.0) / MathLib.M_PI_2;
          break;
        }
        case DC_LONGITUDE:
          c = MathLib.atan2(z[1], z[0]) / (2.0 * MathLib.M_PI) + 0.5;
          break;
        case DC_WYTHOFF_ANGLE:
          c = MathLib.atan2(fzy - _tgUy, fzx - _tgUx) / (2.0 * MathLib.M_PI) + 0.5;
          break;
        default:
          c = pAffineTP.color;
          break;
      }
      pVarTP.color = finishColour(c, pAffineTP.color, cyclicMode(direct_color));
    }
  }

  /** nearest point on an allowed side of the planar triangle (z is inside the triangle) */
  private double[] nearestTriEdge(double x, double y) {
    double[] best = null;
    double bestD = 1.0e300;
    if (_edgeAB) {
      double px = limitVal(x, 0.0, _tgBx);
      double d = sq(px - x) + y * y;
      if (d < bestD) {
        bestD = d;
        best = new double[]{px, 0.0};
      }
    }
    if (_edgeAC) {
      double len = MathLib.sqrt(_tgCx * _tgCx + _tgCy * _tgCy);
      double t = limitVal(x * _tgCosA + y * _tgSinA, 0.0, len);
      double px = t * _tgCosA, py = t * _tgSinA;
      double d = sq(px - x) + sq(py - y);
      if (d < bestD) {
        bestD = d;
        best = new double[]{px, py};
      }
    }
    if (_edgeBC) {
      double[] pt = new double[]{x, y};
      projectThird(pt);
      // on the arc / segment BC exactly when it lies inside the wedge 0 <= angle <= pi/p
      boolean onSide = pt[1] >= -1.0e-12 && pt[0] * _tgSinA - pt[1] * _tgCosA >= -1.0e-12;
      if (_tgGeom == GEOM_EUCLIDEAN) {
        double tx = _tgCx - _tgBx, ty = _tgCy;
        double t = ((pt[0] - _tgBx) * tx + pt[1] * ty) / (tx * tx + ty * ty);
        onSide = t >= 0.0 && t <= 1.0;
      }
      if (!onSide) {
        double dB = sq(x - _tgBx) + y * y, dC = sq(x - _tgCx) + sq(y - _tgCy);
        pt = (dB <= dC) ? new double[]{_tgBx, 0.0} : new double[]{_tgCx, _tgCy};
      }
      double d = sq(pt[0] - x) + sq(pt[1] - y);
      if (d < bestD) {
        best = pt;
      }
    }
    return best;
  }

  // ---------------------------------------------------------------------------------------------

  private double angleTo(double x, double y, double z) {
    return MathLib.acos(limitVal(x * _ux + y * _uy + z * _uz, -1.0, 1.0));
  }

  /** the distinct points of the orbit of U (optionally together with their antipodes), U first */
  private double[][] distinctOrbit(boolean withAntipodes) {
    double[][] pts = new double[withAntipodes ? 2 * _size + 1 : _size + 1][];
    int m = 0;
    pts[m++] = new double[]{_ux, _uy, _uz};
    int passes = withAntipodes ? 2 : 1;
    for (int pass = 0; pass < passes; pass++) {
      double sg = (pass == 0) ? 1.0 : -1.0;
      for (int k = 0; k < _size; k++) {
        double[] o = _orbitT[k];
        double x = sg * o[0], y = sg * o[1], z = sg * o[2];
        boolean dup = false;
        for (int j = 0; j < m; j++) {
          double[] q = pts[j];
          if (MathLib.fabs(q[0] - x) + MathLib.fabs(q[1] - y) + MathLib.fabs(q[2] - z) < 1.0e-9) {
            dup = true;
            break;
          }
        }
        if (!dup)
          pts[m++] = new double[]{x, y, z};
      }
    }
    double[][] res = new double[m][];
    for (int i = 0; i < m; i++)
      res[i] = pts[i];
    return res;
  }

  /**
   * Exact cosine of the covering radius of a symmetric point set whose first point is U: the
   * smallest dot(p, U) over the Voronoi cell of U. That cell is an intersection of hemispheres, so
   * the minimum is at a cell vertex (equidistant from U and two other points), at the point of a cell
   * edge farthest from U (-(U+V) normalised), or at -U. Every candidate is checked for membership in
   * the cell; candidates that cannot improve the current best are not checked.
   */
  private static double coveringCos(double[][] pts) {
    int m = pts.length;
    double ux = pts[0][0], uy = pts[0][1], uz = pts[0][2];
    double best = 2.0;
    // -U
    best = tryCandidate(pts, -ux, -uy, -uz, best);
    // farthest point of each bisector arc
    for (int i = 1; i < m; i++) {
      double sx = ux + pts[i][0], sy = uy + pts[i][1], sz = uz + pts[i][2];
      double l = MathLib.sqrt(sx * sx + sy * sy + sz * sz);
      if (l > 1.0e-12)
        best = tryCandidate(pts, -sx / l, -sy / l, -sz / l, best);
    }
    // cell vertices: the points equidistant from U, V and W
    for (int i = 1; i < m; i++) {
      double ax = pts[i][0] - ux, ay = pts[i][1] - uy, az = pts[i][2] - uz;
      for (int j = i + 1; j < m; j++) {
        double bx = pts[j][0] - ux, by = pts[j][1] - uy, bz = pts[j][2] - uz;
        double nx = ay * bz - az * by, ny = az * bx - ax * bz, nz = ax * by - ay * bx;
        double l = MathLib.sqrt(nx * nx + ny * ny + nz * nz);
        if (l < 1.0e-12)
          continue;
        nx /= l;
        ny /= l;
        nz /= l;
        best = tryCandidate(pts, nx, ny, nz, best);
        best = tryCandidate(pts, -nx, -ny, -nz, best);
      }
    }
    return best;
  }

  /** returns min(best, dot(c, U)) if c lies in the Voronoi cell of U (= pts[0]), else best */
  private static double tryCandidate(double[][] pts, double cx, double cy, double cz, double best) {
    double du = cx * pts[0][0] + cy * pts[0][1] + cz * pts[0][2];
    if (du >= best)
      return best;
    for (int k = 1; k < pts.length; k++) {
      double d = cx * pts[k][0] + cy * pts[k][1] + cz * pts[k][2];
      if (d > du + 1.0e-10)
        return best;
    }
    return du;
  }

  private static double frac(double v) {
    return v - MathLib.floor(v);
  }

  private static double[] diag(double a, double b, double c) {
    return new double[]{a, 0, 0, 0, b, 0, 0, 0, c};
  }

  private static double[] rotZ(double a) {
    double c = MathLib.cos(a), s = MathLib.sin(a);
    return new double[]{c, -s, 0, s, c, 0, 0, 0, 1};
  }

  private static double[] scale(double[] a, double f) {
    double[] r = new double[9];
    for (int i = 0; i < 9; i++)
      r[i] = a[i] * f;
    return r;
  }

  /** reflection I - 2 n n^T for a unit normal n */
  private static double[] householder(double nx, double ny, double nz) {
    return new double[]{
        1 - 2 * nx * nx, -2 * nx * ny, -2 * nx * nz,
        -2 * ny * nx, 1 - 2 * ny * ny, -2 * ny * nz,
        -2 * nz * nx, -2 * nz * ny, 1 - 2 * nz * nz};
  }

  private static double[] mul(double[] a, double[] b) {
    double[] r = new double[9];
    for (int i = 0; i < 3; i++)
      for (int j = 0; j < 3; j++)
        r[i * 3 + j] = a[i * 3] * b[j] + a[i * 3 + 1] * b[3 + j] + a[i * 3 + 2] * b[6 + j];
    return r;
  }

  private static double det(double[] a) {
    return a[0] * (a[4] * a[8] - a[5] * a[7]) - a[1] * (a[3] * a[8] - a[5] * a[6]) + a[2] * (a[3] * a[7] - a[4] * a[6]);
  }

  private static boolean same(double[] a, double[] b) {
    for (int i = 0; i < 9; i++)
      if (MathLib.fabs(a[i] - b[i]) > 1.0e-6)
        return false;
    return true;
  }

  /** Rz * Ry * Rx, angles in degrees */
  private static double[] eulerDeg(double degX, double degY, double degZ) {
    double a = degX * MathLib.M_PI / 180.0, b = degY * MathLib.M_PI / 180.0, c = degZ * MathLib.M_PI / 180.0;
    double ca = MathLib.cos(a), sa = MathLib.sin(a), cb = MathLib.cos(b), sb = MathLib.sin(b), cc = MathLib.cos(c), sc = MathLib.sin(c);
    double[] rx = {1, 0, 0, 0, ca, -sa, 0, sa, ca};
    double[] ry = {cb, 0, sb, 0, 1, 0, -sb, 0, cb};
    double[] rz = {cc, -sc, 0, sc, cc, 0, 0, 0, 1};
    return mul(rz, mul(ry, rx));
  }

  /** closure of the generators under multiplication (breadth first), identity first */
  private static double[][] closure(double[][] gens) {
    double[][] elems = new double[MAX_GROUP_SIZE][];
    int size = 0;
    elems[size++] = diag(1, 1, 1);
    for (int head = 0; head < size; head++) {
      for (int gk = 0; gk < gens.length; gk++) {
        double[] cand = mul(gens[gk], elems[head]);
        boolean found = false;
        for (int k = 0; k < size; k++) {
          if (same(cand, elems[k])) {
            found = true;
            break;
          }
        }
        if (!found && size < MAX_GROUP_SIZE)
          elems[size++] = cand;
      }
    }
    double[][] res = new double[size][];
    for (int i = 0; i < size; i++)
      res[i] = elems[i];
    return res;
  }

  /** the proper rotations (det > 0) of a group */
  private static double[][] rotationsOf(double[][] g) {
    int cnt = 0;
    for (int i = 0; i < g.length; i++)
      if (det(g[i]) > 0.0)
        cnt++;
    double[][] res = new double[cnt][];
    int k = 0;
    for (int i = 0; i < g.length; i++)
      if (det(g[i]) > 0.0)
        res[k++] = g[i];
    return res;
  }

  private void setGroup(double[][] elems) {
    int size = elems.length;
    _elems = elems;
    _odd = new boolean[size];
    _orbitT = new double[size][];
    int[] rot = new int[size];
    int rotSize = 0;
    for (int i = 0; i < size; i++) {
      double[] g = elems[i];
      _odd[i] = det(g) < 0.0;
      if (!_odd[i])
        rot[rotSize++] = i;
      _orbitT[i] = new double[]{
          g[0] * _ux + g[3] * _uy + g[6] * _uz,
          g[1] * _ux + g[4] * _uy + g[7] * _uz,
          g[2] * _ux + g[5] * _uy + g[8] * _uz};
    }
    _size = size;
    _rotIdx = rot;
    _rotSize = rotSize;
  }

  // ---------------------------------------------------------------------------------------------

  @Override
  public String getName() {
    return "polyhedral_sphere";
  }

  @Override
  public String[] getParameterNames() {
    return paramNames;
  }

  @Override
  public Object[] getParameterValues() {
    return new Object[]{
        Integer.valueOf(group),
        Integer.valueOf(order),
        Double.valueOf(radius),
        Double.valueOf(rot_x),
        Double.valueOf(rot_y),
        Double.valueOf(rot_z),
        Double.valueOf(view_x),
        Double.valueOf(view_y),
        Double.valueOf(snap),
        Double.valueOf(wythoff_a),
        Double.valueOf(wythoff_b),
        Double.valueOf(wythoff_c),
        Integer.valueOf(tiles),
        Double.valueOf(spin),
        Integer.valueOf(projection),
        Integer.valueOf(direct_color),
        Integer.valueOf(input_3d),
        Double.valueOf(facet),
        Double.valueOf(relief),
        Double.valueOf(relief_freq),
        Double.valueOf(thickness),
        Integer.valueOf(layers),
        Double.valueOf(depth_twist),
        Integer.valueOf(stellation),
        Double.valueOf(edges),
        Integer.valueOf(edge_mode),
        Double.valueOf(boost),
        Double.valueOf(boost_twist),
        Double.valueOf(boost_tilt),
        Integer.valueOf(tri_q),
        Integer.valueOf(tri_r),
        Integer.valueOf(tri_depth),
        Integer.valueOf(tri_model),
        Double.valueOf(dc_scale),
        Double.valueOf(dc_offset),
        Integer.valueOf(dc_wrap),
        Double.valueOf(dc_blend),
        Integer.valueOf(ortho_back),
        Integer.valueOf(lift),
        Double.valueOf(lift_scale)};
  }

  @Override
  public void setParameter(String pName, double pValue) {
    if (PARAM_GROUP.equalsIgnoreCase(pName))
      group = limitIntVal(Tools.FTOI(pValue), GROUP_TETRAHEDRAL, GROUP_MAX);
    else if (PARAM_ORDER.equalsIgnoreCase(pName))
      order = limitIntVal(Tools.FTOI(pValue), 1, 64);
    else if (PARAM_RADIUS.equalsIgnoreCase(pName))
      radius = (MathLib.fabs(pValue) < 1.0e-6) ? 1.0e-6 : pValue;
    else if (PARAM_ROT_X.equalsIgnoreCase(pName))
      rot_x = pValue;
    else if (PARAM_ROT_Y.equalsIgnoreCase(pName))
      rot_y = pValue;
    else if (PARAM_ROT_Z.equalsIgnoreCase(pName))
      rot_z = pValue;
    else if (PARAM_VIEW_X.equalsIgnoreCase(pName))
      view_x = pValue;
    else if (PARAM_VIEW_Y.equalsIgnoreCase(pName))
      view_y = pValue;
    else if (PARAM_SNAP.equalsIgnoreCase(pName))
      snap = pValue;
    else if (PARAM_WYTHOFF_A.equalsIgnoreCase(pName))
      wythoff_a = pValue;
    else if (PARAM_WYTHOFF_B.equalsIgnoreCase(pName))
      wythoff_b = pValue;
    else if (PARAM_WYTHOFF_C.equalsIgnoreCase(pName))
      wythoff_c = pValue;
    else if (PARAM_TILES.equalsIgnoreCase(pName))
      tiles = limitIntVal(Tools.FTOI(pValue), TILES_ALL, TILES_ROTATIONS);
    else if (PARAM_SPIN.equalsIgnoreCase(pName))
      spin = pValue;
    else if (PARAM_PROJECTION.equalsIgnoreCase(pName))
      projection = limitIntVal(Tools.FTOI(pValue), PROJ_STEREOGRAPHIC, PROJ_SPHERE_CHAIN);
    else if (PARAM_DIRECT_COLOR.equalsIgnoreCase(pName))
      direct_color = limitIntVal(Tools.FTOI(pValue), DC_OFF, DC_MAX);
    else if (PARAM_INPUT_3D.equalsIgnoreCase(pName))
      input_3d = limitIntVal(Tools.FTOI(pValue), 0, 1);
    else if (PARAM_FACET.equalsIgnoreCase(pName))
      facet = pValue;
    else if (PARAM_RELIEF.equalsIgnoreCase(pName))
      relief = pValue;
    else if (PARAM_RELIEF_FREQ.equalsIgnoreCase(pName))
      relief_freq = pValue;
    else if (PARAM_THICKNESS.equalsIgnoreCase(pName))
      thickness = limitVal(pValue, 0.0, 1.0);
    else if (PARAM_LAYERS.equalsIgnoreCase(pName))
      layers = limitIntVal(Tools.FTOI(pValue), 0, 64);
    else if (PARAM_DEPTH_TWIST.equalsIgnoreCase(pName))
      depth_twist = pValue;
    else if (PARAM_STELLATION.equalsIgnoreCase(pName))
      stellation = limitIntVal(Tools.FTOI(pValue), 0, MAX_STELLATION);
    else if (PARAM_EDGES.equalsIgnoreCase(pName))
      edges = limitVal(pValue, 0.0, 1.0);
    else if (PARAM_EDGE_MODE.equalsIgnoreCase(pName))
      edge_mode = limitIntVal(Tools.FTOI(pValue), EDGE_TILES, EDGE_MIRRORS);
    else if (PARAM_BOOST.equalsIgnoreCase(pName))
      boost = pValue;
    else if (PARAM_BOOST_TWIST.equalsIgnoreCase(pName))
      boost_twist = pValue;
    else if (PARAM_BOOST_TILT.equalsIgnoreCase(pName))
      boost_tilt = pValue;
    else if (PARAM_TRI_Q.equalsIgnoreCase(pName))
      tri_q = limitIntVal(Tools.FTOI(pValue), 2, 64);
    else if (PARAM_TRI_R.equalsIgnoreCase(pName))
      tri_r = limitIntVal(Tools.FTOI(pValue), 2, 64);
    else if (PARAM_TRI_DEPTH.equalsIgnoreCase(pName))
      tri_depth = limitIntVal(Tools.FTOI(pValue), 0, 1000);
    else if (PARAM_TRI_MODEL.equalsIgnoreCase(pName))
      tri_model = limitIntVal(Tools.FTOI(pValue), MODEL_DISK, MODEL_KLEIN);
    else if (PARAM_DC_SCALE.equalsIgnoreCase(pName))
      dc_scale = pValue;
    else if (PARAM_DC_OFFSET.equalsIgnoreCase(pName))
      dc_offset = pValue;
    else if (PARAM_DC_WRAP.equalsIgnoreCase(pName))
      dc_wrap = limitIntVal(Tools.FTOI(pValue), WRAP_AUTO, WRAP_MIRROR);
    else if (PARAM_DC_BLEND.equalsIgnoreCase(pName))
      dc_blend = limitVal(pValue, 0.0, 1.0);
    else if (PARAM_ORTHO_BACK.equalsIgnoreCase(pName))
      ortho_back = limitIntVal(Tools.FTOI(pValue), 0, 1);
    else if (PARAM_LIFT.equalsIgnoreCase(pName))
      lift = limitIntVal(Tools.FTOI(pValue), LIFT_STEREOGRAPHIC, LIFT_MATCHED);
    else if (PARAM_LIFT_SCALE.equalsIgnoreCase(pName))
      lift_scale = (pValue < 0.0) ? 0.0 : pValue;
    else
      throw new IllegalArgumentException(pName);
  }

  @Override
  public void randomize() {
  	group = (int) (Math.random() * 16);
  	order = (int) (Math.random() * 64);
  	radius = Math.random() + 0.5;
  	if (Math.random() < 0.5) {
  		rot_x = 0.0;
  		rot_y = 0.0;
  		rot_z = 0.0;
  	} else {
  		rot_x = Math.random() * 360.0 - 180.0;
  		rot_y = Math.random() * 360.0 - 180.0;
  		rot_z = Math.random() * 360.0 - 180.0;
  	}
  	if (Math.random() < 0.5) {
  		view_x = 0.0;
  		view_y = 0.0;
  	} else {
  		view_x = Math.random() * 360.0 - 180.0;
  		view_y = Math.random() * 360.0 - 180.0;
  	}
  	if (Math.random() < 0.5) {
  		snap = 0.0;
  	} else if (Math.random() < 0.5) {
  		snap = Math.random() * 2.0;
  	} else {
  		snap = Math.random() * 9.0 - 4.0;
  	}
  	wythoff_a = Math.random() * 4.0 - 1.0;
  	wythoff_b = Math.random() * 4.0 - 1.0;
  	wythoff_c = Math.random() * 4.0 - 1.0;
  	tiles = (int) (Math.random() * 3);
  	if (Math.random() < 0.5) {
  		spin = 0.0;
  	} else if (Math.random() < 0.8) {
  		spin = Math.random() * 0.6 - 0.3;
  	} else {
  		spin = Math.random() * 3.0 - 1.5;
  	}
  	projection = (int) (Math.random() * 6);
  	if (Math.random() < 0.5) {
  		direct_color = 0;
  	} else {
  		direct_color = (int) (Math.random() * 14);
  	}
  	input_3d = (int) (Math.random() * 2);
  	if (Math.random() < 0.5) {
  		facet = 0.0;
  	} else {
  		facet = Math.random() * 5.0 - 2.5;
  	}
  	if (Math.random() < 0.5) {
  		relief = 0.0;
  	} else {
  		relief = Math.random() - 0.5;
  	}
  	relief_freq = Math.random() * 2.0;
  	if (Math.random() < 0.5) {
  		thickness = 0.0;
  	} else {
  		thickness = Math.random();
  	}
  	if (Math.random() < 0.6) {
  		layers = (int) (Math.random() * 7);
  	} else {
  		layers = (int) (Math.random() * 40);
  	}
  	depth_twist = Math.random() * 360.0 - 180.0;
  	stellation = (int) (Math.random() * 17);
  	if (Math.random() < 0.5) {
  		edges = 0.0;
  	} else {
  		edges = Math.random();
  	}
  	edge_mode = (int) (Math.random() * 2);
  	boost = Math.random() * 2.0 - 1.0;
  	if (Math.random() < 0.5) {
  		boost_twist = 0.0;
  		boost_tilt = 0.0;
  	} else {
	  	boost_twist = Math.random() * 360.0 - 180.0;
	  	boost_tilt = Math.random() * 360.0 - 180.0;
  	}
  	tri_q = (int) (Math.random() * 60) + 2;
  	tri_r = (int) (Math.random() * 60) + 2;
  	tri_depth = (int) (Math.random() * 40 + 20);
  	tri_model = (int) (Math.random() * 3);
  	dc_scale = Math.random() * 6.0 - 3.0;
  	dc_offset = Math.random();
  	dc_wrap = (int) (Math.random() * 4);
  	dc_blend = Math.random();
  	ortho_back = (int) (Math.random() * 2);
  	lift = (int) (Math.random() * 2);
  	lift_scale = Math.random();
  }

  @Override
  public VariationFuncType[] getVariationTypes() {
    return new VariationFuncType[]{VariationFuncType.VARTYPE_2D, VariationFuncType.VARTYPE_3D, VariationFuncType.VARTYPE_DC};
  }
}
