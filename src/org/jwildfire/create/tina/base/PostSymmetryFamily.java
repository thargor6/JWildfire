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

import java.util.ArrayList;
import java.util.List;

/**
 * The families of post symmetry types, as the editor shows them: the Symmetry type box lists the families, and
 * a second box next to it the members of the chosen family (the groups of that family). This is only the
 * editor's grouping; flames keep storing the PostSymmetryType itself.
 */
public enum PostSymmetryFamily {
  NONE, X_AXIS, Y_AXIS, POINT, DIHEDRAL, WALLPAPER, FRIEZE, QUASIPERIODIC, HYPERBOLIC, SPACE_GROUP, POLYHEDRAL;

  /** a member of a family: the type and the text shown in the second box */
  public static class Member {
    private final PostSymmetryType type;
    private final String label;

    public Member(PostSymmetryType pType, String pLabel) {
      type = pType;
      label = pLabel;
    }

    public PostSymmetryType getType() {
      return type;
    }

    @Override
    public String toString() {
      return label;
    }
  }

  /** the family of a type */
  public static PostSymmetryFamily of(PostSymmetryType pType) {
    if (pType == null) {
      return NONE;
    }
    if (pType.isWallpaperGroup()) {
      return WALLPAPER;
    }
    if (pType.isFriezeGroup()) {
      return FRIEZE;
    }
    if (pType.isQuasiperiodic()) {
      return QUASIPERIODIC;
    }
    if (pType.isHyperbolic()) {
      return HYPERBOLIC;
    }
    if (pType.isSpaceGroup()) {
      return SPACE_GROUP;
    }
    if (pType.isPolyhedral()) {
      return POLYHEDRAL;
    }
    switch (pType) {
      case X_AXIS:
        return X_AXIS;
      case Y_AXIS:
        return Y_AXIS;
      case POINT:
        return POINT;
      case DIHEDRAL:
        return DIHEDRAL;
      default:
        return NONE;
    }
  }

  /** whether the family has a choice of groups (shown in the second box) */
  public boolean hasMembers() {
    return getMembers().size() > 1;
  }

  /** the types of the family, in the order the editor lists them, with their labels */
  public List<Member> getMembers() {
    List<Member> res = new ArrayList<Member>();
    switch (this) {
      case WALLPAPER:
        res.add(new Member(PostSymmetryType.P1, "P1  translations only"));
        res.add(new Member(PostSymmetryType.P2, "P2  half turns"));
        res.add(new Member(PostSymmetryType.PM, "PM  mirrors"));
        res.add(new Member(PostSymmetryType.PG, "PG  glides"));
        res.add(new Member(PostSymmetryType.CM, "CM  mirrors, glides"));
        res.add(new Member(PostSymmetryType.PMM, "PMM  two mirror sets"));
        res.add(new Member(PostSymmetryType.PMG, "PMG  mirrors, glides, half turns"));
        res.add(new Member(PostSymmetryType.PGG, "PGG  glides, half turns"));
        res.add(new Member(PostSymmetryType.CMM, "CMM  centred, two mirror sets"));
        res.add(new Member(PostSymmetryType.P4, "P4  4-fold"));
        res.add(new Member(PostSymmetryType.P4M, "P4M  4-fold, mirrors"));
        res.add(new Member(PostSymmetryType.P4G, "P4G  4-fold, glides"));
        res.add(new Member(PostSymmetryType.P3, "P3  3-fold"));
        res.add(new Member(PostSymmetryType.P3M1, "P3M1  3-fold, all on mirrors"));
        res.add(new Member(PostSymmetryType.P31M, "P31M  3-fold, some off mirrors"));
        res.add(new Member(PostSymmetryType.P6, "P6  6-fold"));
        res.add(new Member(PostSymmetryType.P6M, "P6M  6-fold, mirrors"));
        break;
      case FRIEZE:
        res.add(new Member(PostSymmetryType.FRIEZE_P1, "P1  hop"));
        res.add(new Member(PostSymmetryType.FRIEZE_P11G, "P11G  step"));
        res.add(new Member(PostSymmetryType.FRIEZE_P1M1, "P1M1  sidle"));
        res.add(new Member(PostSymmetryType.FRIEZE_P2, "P2  spinning hop"));
        res.add(new Member(PostSymmetryType.FRIEZE_P2MG, "P2MG  spinning sidle"));
        res.add(new Member(PostSymmetryType.FRIEZE_P11M, "P11M  jump"));
        res.add(new Member(PostSymmetryType.FRIEZE_P2MM, "P2MM  spinning jump"));
        break;
      case QUASIPERIODIC:
        res.add(new Member(PostSymmetryType.QUASI_5, "5-fold  Penrose"));
        res.add(new Member(PostSymmetryType.QUASI_8, "8-fold  Ammann-Beenker"));
        res.add(new Member(PostSymmetryType.QUASI_10, "10-fold  Penrose rhombs"));
        res.add(new Member(PostSymmetryType.QUASI_12, "12-fold  squares, rhombs"));
        break;
      case HYPERBOLIC:
        res.add(new Member(PostSymmetryType.HYPERBOLIC, "rotations"));
        res.add(new Member(PostSymmetryType.HYPERBOLIC_M, "+ mirrors"));
        break;
      case POLYHEDRAL:
        res.add(new Member(PostSymmetryType.POLY_T, "T  tetrahedral rotations (12)"));
        res.add(new Member(PostSymmetryType.POLY_TD, "Td  tetrahedral (24)"));
        res.add(new Member(PostSymmetryType.POLY_TH, "Th  pyritohedral (24)"));
        res.add(new Member(PostSymmetryType.POLY_O, "O  octahedral rotations (24)"));
        res.add(new Member(PostSymmetryType.POLY_OH, "Oh  octahedral (48)"));
        res.add(new Member(PostSymmetryType.POLY_I, "I  icosahedral rotations (60)"));
        res.add(new Member(PostSymmetryType.POLY_IH, "Ih  icosahedral (120)"));
        break;
      case X_AXIS:
        res.add(new Member(PostSymmetryType.X_AXIS, "X_AXIS"));
        break;
      case Y_AXIS:
        res.add(new Member(PostSymmetryType.Y_AXIS, "Y_AXIS"));
        break;
      case POINT:
        res.add(new Member(PostSymmetryType.POINT, "POINT"));
        break;
      case DIHEDRAL:
        res.add(new Member(PostSymmetryType.DIHEDRAL, "DIHEDRAL"));
        break;
      case SPACE_GROUP:
        res.add(new Member(PostSymmetryType.SPACE_GROUP, "SPACE_GROUP"));
        break;
      default:
        res.add(new Member(PostSymmetryType.NONE, "NONE"));
        break;
    }
    return res;
  }

  /** the type chosen when the family is picked without an earlier choice */
  public PostSymmetryType getDefaultType() {
    switch (this) {
      case WALLPAPER:
        return PostSymmetryType.P4M;
      case FRIEZE:
        return PostSymmetryType.FRIEZE_P2MM;
      case QUASIPERIODIC:
        return PostSymmetryType.QUASI_5;
      case HYPERBOLIC:
        return PostSymmetryType.HYPERBOLIC_M;
      case POLYHEDRAL:
        return PostSymmetryType.POLY_IH;
      default:
        return getMembers().get(0).getType();
    }
  }
}
