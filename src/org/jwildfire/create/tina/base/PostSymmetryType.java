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
package org.jwildfire.create.tina.base;

/**
 * Post symmetry types:
 * <ul>
 * <li>NONE, POINT (n-fold rotation), X_AXIS, Y_AXIS: the original JWildfire symmetries</li>
 * <li>DIHEDRAL: n-fold rotation plus n mirrors (rosette groups D_n)</li>
 * <li>the 17 wallpaper groups (crystallographic plane groups, international notation)</li>
 * <li>the 7 frieze groups (strip patterns, international notation FRIEZE_P1 ... FRIEZE_P2MM)</li>
 * <li>quasiperiodic tilings with 5-, 8-, 10- and 12-fold symmetry (de Bruijn multigrid), one copy of
 * the flame per tile</li>
 * <li>hyperbolic {p, q} tilings of the Poincare disk (Escher's Circle Limit): HYPERBOLIC with the rotations
 * of the tiling, HYPERBOLIC_M also with its mirrors</li>
 * <li>SPACE_GROUP: one of the 230 crystallographic space groups, for 3D flames</li>
 * <li>the 7 polyhedral point groups in 3D (Schoenflies notation): POLY_T, POLY_TD, POLY_TH (tetrahedral),
 * POLY_O, POLY_OH (octahedral), POLY_I, POLY_IH (icosahedral); T, O and I are the rotations only</li>
 * </ul>
 */
public enum PostSymmetryType {
  NONE, POINT, X_AXIS, Y_AXIS,
  // wallpaper groups
  P1(LatticeType.OBLIQUE), P2(LatticeType.OBLIQUE),
  PM(LatticeType.RECTANGULAR), PG(LatticeType.RECTANGULAR), CM(LatticeType.CENTRED),
  PMM(LatticeType.RECTANGULAR), PMG(LatticeType.RECTANGULAR), PGG(LatticeType.RECTANGULAR), CMM(LatticeType.CENTRED),
  P4(LatticeType.SQUARE), P4M(LatticeType.SQUARE), P4G(LatticeType.SQUARE),
  P3(LatticeType.HEXAGONAL), P3M1(LatticeType.HEXAGONAL), P31M(LatticeType.HEXAGONAL), P6(LatticeType.HEXAGONAL), P6M(LatticeType.HEXAGONAL),
  // rosette with mirrors
  DIHEDRAL(Kind.ROSETTE),
  // frieze groups (Conway's names: hop, step, sidle, spinning hop, spinning sidle, jump, spinning jump)
  FRIEZE_P1(Kind.FRIEZE), FRIEZE_P11G(Kind.FRIEZE), FRIEZE_P1M1(Kind.FRIEZE), FRIEZE_P2(Kind.FRIEZE),
  FRIEZE_P2MG(Kind.FRIEZE), FRIEZE_P11M(Kind.FRIEZE), FRIEZE_P2MM(Kind.FRIEZE),
  // quasiperiodic tilings
  QUASI_5(Kind.QUASI, 5), QUASI_8(Kind.QUASI, 8), QUASI_10(Kind.QUASI, 10), QUASI_12(Kind.QUASI, 12),
  // hyperbolic {p, q} tilings of the Poincare disk: rotations only, and with mirrors
  HYPERBOLIC(Kind.HYPERBOLIC), HYPERBOLIC_M(Kind.HYPERBOLIC),
  // the 230 three-dimensional space groups (the group is chosen with Flame.postSymmetrySpaceGroup)
  SPACE_GROUP(Kind.SPACE),
  // the polyhedral point groups in 3D: rotations only (T, O, I) and with mirrors / inversion (Td, Th, Oh, Ih)
  POLY_T(Kind.POLYHEDRAL, 12), POLY_TD(Kind.POLYHEDRAL, 24), POLY_TH(Kind.POLYHEDRAL, 24), POLY_O(Kind.POLYHEDRAL, 24),
  POLY_OH(Kind.POLYHEDRAL, 48), POLY_I(Kind.POLYHEDRAL, 60), POLY_IH(Kind.POLYHEDRAL, 120);

  public enum LatticeType {
    NONE, OBLIQUE, RECTANGULAR, CENTRED, SQUARE, HEXAGONAL
  }

  public enum Kind {
    BASIC, ROSETTE, WALLPAPER, FRIEZE, QUASI, HYPERBOLIC, SPACE, POLYHEDRAL
  }

  private final LatticeType latticeType;
  private final Kind kind;
  private final int fold;

  private PostSymmetryType() {
    latticeType = LatticeType.NONE;
    kind = Kind.BASIC;
    fold = 0;
  }

  private PostSymmetryType(LatticeType pLatticeType) {
    latticeType = pLatticeType;
    kind = Kind.WALLPAPER;
    fold = 0;
  }

  private PostSymmetryType(Kind pKind) {
    this(pKind, 0);
  }

  private PostSymmetryType(Kind pKind, int pFold) {
    latticeType = LatticeType.NONE;
    kind = pKind;
    fold = pFold;
  }

  public Kind getKind() {
    return kind;
  }

  public boolean isWallpaperGroup() {
    return kind == Kind.WALLPAPER;
  }

  public boolean isFriezeGroup() {
    return kind == Kind.FRIEZE;
  }

  public boolean isQuasiperiodic() {
    return kind == Kind.QUASI;
  }

  public boolean isHyperbolic() {
    return kind == Kind.HYPERBOLIC;
  }

  /** the 3D space groups */
  public boolean isSpaceGroup() {
    return kind == Kind.SPACE;
  }

  /** the polyhedral point groups in 3D */
  public boolean isPolyhedral() {
    return kind == Kind.POLYHEDRAL;
  }

  /**
   * wallpaper, frieze, quasiperiodic, hyperbolic, space and polyhedral groups: each point goes to a copy chosen
   * at random (RandomCopySymmetry), with the brightness compensated
   */
  public boolean isTiling() {
    return kind == Kind.WALLPAPER || kind == Kind.FRIEZE || kind == Kind.QUASI || kind == Kind.HYPERBOLIC || kind == Kind.SPACE || kind == Kind.POLYHEDRAL;
  }

  /** quasiperiodic types: the rotational symmetry (5, 8, 10, 12); polyhedral types: the order of the group */
  public int getFold() {
    return fold;
  }

  public LatticeType getLatticeType() {
    return latticeType;
  }

  /** the lattice shape of this group can be changed with the aspect setting */
  public boolean hasFreeAspect() {
    return latticeType == LatticeType.OBLIQUE || latticeType == LatticeType.RECTANGULAR || latticeType == LatticeType.CENTRED;
  }

  /** the lattice shape of this group can be changed with the angle setting */
  public boolean hasFreeAngle() {
    return latticeType == LatticeType.OBLIQUE;
  }
}
