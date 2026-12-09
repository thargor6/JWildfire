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
package org.jwildfire.create.tina.swing;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Window;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JColorChooser;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JComponent;
import javax.swing.JSpinner;
import javax.swing.JToggleButton;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.SpinnerNumberModel;

import org.jwildfire.base.Prefs;
import org.jwildfire.base.Tools;
import org.jwildfire.create.tina.base.Flame;
import org.jwildfire.create.tina.base.solidrender.LightGlobe;
import org.jwildfire.create.tina.base.solidrender.ShadowType;
import org.jwildfire.create.tina.render.LightGlobeRenderer;

/**
 * The light globes of the current flame (Solid rendering, Light settings, "Light globes..."): point lights in the
 * scene with a visible glow and optional shadows. Changes that only shade (colour, intensity, reach, glow ...)
 * re-shade the last render; moving a globe that casts shadows, or switching its shadows, renders again (its cube
 * shadow map is made while rendering).
 */
@SuppressWarnings("serial")
public class LightGlobesDialog extends JDialog {
  private final TinaController controller;
  private final JComboBox<String> globeCmb = new JComboBox<>();
  private final JButton addBtn = new JButton("Add"), removeBtn = new JButton("Remove"), colorBtn = new JButton(" ");
  private final JSpinner xSpn = spinner(-1e6, 1e6, 0.01), ySpn = spinner(-1e6, 1e6, 0.01), zSpn = spinner(-1e6, 1e6, 0.01);
  private final JSpinner intensitySpn = spinner(0.0, 1e4, 0.05), reachSpn = spinner(0.0001, 1e6, 0.01);
  private final JSpinner sizeSpn = spinner(0.0, 1e6, 0.005), glowSpn = spinner(0.0, 100.0, 0.05), shadowSpn = spinner(0.0, 1.0, 0.01);
  private final JCheckBox visibleCbx = new JCheckBox("Visible (drawn as a glowing ball)"), shadowsCbx = new JCheckBox("Casts shadows");
  private final JToggleButton placeBtn = new JToggleButton("Place on image");
  private final JLabel hintLbl = new JLabel(" ");
  // placing a globe by clicking the image: the globe it places (null: not placing), and a pick in progress
  private LightGlobe placing;
  private volatile boolean picking;
  private boolean noRefresh = false;

  public LightGlobesDialog(Window owner, TinaController controller) {
    super(owner, "Light globes", ModalityType.MODELESS);
    this.controller = controller;
    setLayout(new BorderLayout(6, 6));

    JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT));
    top.add(new JLabel("Globe"));
    globeCmb.setPrototypeDisplayValue("Globe 10");
    top.add(globeCmb);
    top.add(addBtn);
    top.add(removeBtn);
    placeBtn.setToolTipText("Then click the flame image: the globe goes just in front of the surface there (Esc cancels)");
    top.add(placeBtn);
    add(top, BorderLayout.NORTH);

    JPanel grid = new JPanel(new GridBagLayout());
    grid.setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 8));
    int row = 0;
    row = addRow(grid, row, "X", xSpn, "Position in the flame's own coordinates");
    row = addRow(grid, row, "Y", ySpn, "Position in the flame's own coordinates");
    row = addRow(grid, row, "Z", zSpn, "Position in the flame's own coordinates (height)");
    row = addRow(grid, row, "Colour", colorBtn, "The colour of its light");
    row = addRow(grid, row, "Intensity", intensitySpn, "Brightness of its light");
    row = addRow(grid, row, "Reach", reachSpn, "Distance at which its light has faded to half (flame units)");
    row = addRow(grid, row, "", visibleCbx, "Draw the globe itself, hidden behind nearer surfaces");
    row = addRow(grid, row, "Size", sizeSpn, "Radius of the visible ball (flame units)");
    row = addRow(grid, row, "Glow", glowSpn, "Strength of the glow around the ball");
    row = addRow(grid, row, "", shadowsCbx, "Casts shadows (Shadow type on the Hard shadows tab: FAST or SMOOTH). Its shadow map is made while rendering");
    row = addRow(grid, row, "Shadow darkness", shadowSpn, "How dark its shadows are (1 = black)");
    add(grid, BorderLayout.CENTER);
    hintLbl.setBorder(BorderFactory.createEmptyBorder(0, 8, 6, 8));
    add(hintLbl, BorderLayout.SOUTH);

    globeCmb.addActionListener(e -> { if (!noRefresh) { endPlacing(null); refreshControls(); } });
    addBtn.addActionListener(e -> addGlobe());
    removeBtn.addActionListener(e -> removeGlobe());
    placeBtn.addActionListener(e -> { if (placeBtn.isSelected()) startPlacing(); else endPlacing(null); });
    getRootPane().registerKeyboardAction(e -> { if (placing != null) endPlacing("Placing cancelled."); }, KeyStroke.getKeyStroke("ESCAPE"), JComponent.WHEN_IN_FOCUSED_WINDOW);
    addWindowListener(new java.awt.event.WindowAdapter() {
      @Override
      public void windowClosing(java.awt.event.WindowEvent e) {
        endPlacing(null);
      }
    });
    colorBtn.addActionListener(e -> chooseColor());
    xSpn.addChangeListener(e -> changed(true));
    ySpn.addChangeListener(e -> changed(true));
    zSpn.addChangeListener(e -> changed(true));
    intensitySpn.addChangeListener(e -> changed(false));
    reachSpn.addChangeListener(e -> changed(false));
    sizeSpn.addChangeListener(e -> changed(false));
    glowSpn.addChangeListener(e -> changed(false));
    shadowSpn.addChangeListener(e -> changed(false));
    visibleCbx.addActionListener(e -> changed(false));
    shadowsCbx.addActionListener(e -> changed(true));

    refreshList(0);
    pack();
    setLocationRelativeTo(owner);
  }

  private static JSpinner spinner(double min, double max, double step) {
    JSpinner s = new JSpinner(new SpinnerNumberModel(Math.max(0.0, min), min, max, step));
    JSpinner.NumberEditor ed = new JSpinner.NumberEditor(s, "0.0####");
    s.setEditor(ed);
    ed.getTextField().setColumns(8);
    return s;
  }

  private static int addRow(JPanel grid, int row, String label, java.awt.Component c, String tip) {
    GridBagConstraints g = new GridBagConstraints();
    g.gridy = row;
    g.insets = new Insets(2, 2, 2, 6);
    g.anchor = GridBagConstraints.WEST;
    g.gridx = 0;
    JLabel l = new JLabel(label);
    l.setToolTipText(tip);
    grid.add(l, g);
    g.gridx = 1;
    g.fill = GridBagConstraints.HORIZONTAL;
    g.weightx = 1.0;
    if (c instanceof javax.swing.JComponent) {
      ((javax.swing.JComponent) c).setToolTipText(tip);
    }
    grid.add(c, g);
    return row + 1;
  }

  private Flame flame() {
    return controller.getCurrFlame();
  }

  private List<LightGlobe> globes() {
    Flame f = flame();
    return f != null ? f.getSolidRenderSettings().getGlobes() : null;
  }

  private LightGlobe selected() {
    List<LightGlobe> g = globes();
    int i = globeCmb.getSelectedIndex();
    return g != null && i >= 0 && i < g.size() ? g.get(i) : null;
  }

  private boolean shadowsOn() {
    Flame f = flame();
    return f != null && ShadowType.areShadowsEnabled(f.getSolidRenderSettings().getShadowType());
  }

  /** the width of the flame the view shows (flame units): a new globe's reach and size */
  private double viewWidth() {
    Flame f = flame();
    double ppu = f.getPixelsPerUnit() * f.getCamZoom();
    return ppu > 0 ? f.getWidth() / ppu : 4.0;
  }

  /** call when the flame changed from elsewhere (another flame loaded, undo) */
  public void refreshList(int select) {
    endPlacing(null);
    noRefresh = true;
    try {
      globeCmb.removeAllItems();
      List<LightGlobe> g = globes();
      if (g != null) {
        for (int i = 0; i < g.size(); i++) {
          globeCmb.addItem("Globe " + (i + 1));
        }
        if (g.size() > 0) {
          globeCmb.setSelectedIndex(Math.max(0, Math.min(select, g.size() - 1)));
        }
      }
    }
    finally {
      noRefresh = false;
    }
    refreshControls();
  }

  private void refreshControls() {
    noRefresh = true;
    try {
      Flame f = flame();
      boolean solid = f != null && f.getSolidRenderSettings().isSolidRenderingEnabled();
      LightGlobe g = selected();
      addBtn.setEnabled(solid);
      removeBtn.setEnabled(solid && g != null);
      placeBtn.setEnabled(solid && g != null);
      placeBtn.setSelected(placing != null);
      boolean on = solid && g != null;
      for (java.awt.Component c : new java.awt.Component[] { xSpn, ySpn, zSpn, intensitySpn, reachSpn, sizeSpn, glowSpn, shadowSpn, visibleCbx, shadowsCbx, colorBtn }) {
        c.setEnabled(on);
      }
      if (g != null) {
        xSpn.setValue(g.getX());
        ySpn.setValue(g.getY());
        zSpn.setValue(g.getZ());
        intensitySpn.setValue(g.getIntensity());
        reachSpn.setValue(Math.max(0.0001, g.getReach()));
        sizeSpn.setValue(g.getSize());
        glowSpn.setValue(g.getGlow());
        shadowSpn.setValue(g.getShadowIntensity());
        visibleCbx.setSelected(g.isVisible());
        shadowsCbx.setSelected(g.isCastShadows());
        colorBtn.setBackground(new Color(Tools.roundColor(255.0 * g.getRed()), Tools.roundColor(255.0 * g.getGreen()), Tools.roundColor(255.0 * g.getBlue())));
        sizeSpn.setEnabled(on && g.isVisible());
        glowSpn.setEnabled(on && g.isVisible());
        shadowSpn.setEnabled(on && g.isCastShadows());
      }
      if (placing != null) {
        hintLbl.setText(picking ? "Finding the surface..." : "Click the flame where " + globeCmb.getSelectedItem() + " should go (Esc cancels).");
      }
      else if (!solid) {
        hintLbl.setText("Turn on solid rendering for light globes.");
      }
      else if (g != null && g.isCastShadows() && !shadowsOn()) {
        hintLbl.setText("Set Shadow type (Hard shadows tab) to FAST or SMOOTH for this globe's shadows.");
      }
      else {
        hintLbl.setText(g == null ? "No light globes yet: Add one." : " ");
      }
    }
    finally {
      noRefresh = false;
    }
  }

  private void rerender(boolean geometry) {
    LightGlobe g = selected();
    // a globe that casts shadows: its shadow map is made while rendering
    boolean allowCache = !(geometry && shadowsOn() && (g == null || g.isCastShadows() || shadowsCbx.isSelected()));
    controller.refreshFlameImage(true, false, 1, true, allowCache);
  }

  private void changed(boolean geometry) {
    if (noRefresh) {
      return;
    }
    LightGlobe g = selected();
    if (g == null) {
      return;
    }
    controller.saveUndoPoint();
    boolean wasCasting = g.isCastShadows();
    g.setX(((Number) xSpn.getValue()).doubleValue());
    g.setY(((Number) ySpn.getValue()).doubleValue());
    g.setZ(((Number) zSpn.getValue()).doubleValue());
    g.setIntensity(((Number) intensitySpn.getValue()).doubleValue());
    g.setReach(((Number) reachSpn.getValue()).doubleValue());
    g.setSize(((Number) sizeSpn.getValue()).doubleValue());
    g.setGlow(((Number) glowSpn.getValue()).doubleValue());
    g.setShadowIntensity(((Number) shadowSpn.getValue()).doubleValue());
    g.setVisible(visibleCbx.isSelected());
    g.setCastShadows(shadowsCbx.isSelected());
    refreshControls();
    rerender(geometry || wasCasting != g.isCastShadows());
  }

  private void addGlobe() {
    Flame f = flame();
    if (f == null) {
      return;
    }
    controller.saveUndoPoint();
    double vw = viewWidth();
    LightGlobe g = f.getSolidRenderSettings().addGlobe();
    g.setX(f.getCentreX());
    g.setY(f.getCentreY());
    g.setZ(vw * 0.1);
    g.setIntensity(2.0);
    g.setReach(vw * 0.08);
    g.setSize(vw * 0.012);
    refreshList(f.getSolidRenderSettings().getGlobes().size() - 1);
    controller.refreshFlameImage(true, false, 1, true, true);
  }

  private void removeGlobe() {
    LightGlobe g = selected();
    if (g == null) {
      return;
    }
    controller.saveUndoPoint();
    boolean cast = g.isCastShadows() && shadowsOn();
    int i = globeCmb.getSelectedIndex();
    globes().remove(g);
    refreshList(i - 1);
    controller.refreshFlameImage(true, false, 1, true, !cast);
  }

  // ---------------------------------------------------------------- placing a globe by clicking the image

  private void startPlacing() {
    LightGlobe g = selected();
    if (g == null) {
      endPlacing(null);
      return;
    }
    placing = g;
    controller.setFlamePanelPickHandler((u, v) -> SwingUtilities.invokeLater(() -> picked(u, v)));
    refreshControls();
  }

  /** stops waiting for a click; pMessage (or nothing) in the hint */
  private void endPlacing(String pMessage) {
    boolean was = placing != null;
    placing = null;
    if (controller.getFlamePanelPickHandler() != null) {
      controller.setFlamePanelPickHandler(null);
    }
    if (was) {
      refreshControls();
      if (pMessage != null) {
        hintLbl.setText(pMessage);
      }
    }
    else {
      placeBtn.setSelected(false);
    }
  }

  private void picked(double u, double v) {
    final LightGlobe g = placing;
    final Flame f = flame();
    if (g == null || f == null || picking || !f.getSolidRenderSettings().getGlobes().contains(g)) {
      endPlacing(null);
      return;
    }
    picking = true;
    final int w = Math.max(16, controller.getFlamePanel().getWidth()), h = Math.max(16, controller.getFlamePanel().getHeight());
    final Flame copy = f.makeCopy();
    refreshControls();
    setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.WAIT_CURSOR));
    new Thread(() -> {
      double hit[] = null;
      try {
        hit = LightGlobeRenderer.pickSurface(copy, Prefs.getPrefs(), u, v, w, h);
      }
      catch (Throwable ex) {
        ex.printStackTrace();
      }
      final double res[] = hit;
      SwingUtilities.invokeLater(() -> placeAt(g, res));
    }, "LightGlobePick").start();
  }

  private void placeAt(LightGlobe g, double[] hit) {
    picking = false;
    setCursor(null);
    if (placing != g) {
      refreshControls();
      return;
    }
    if (hit == null) {
      // keep waiting for a click on the flame
      refreshControls();
      hintLbl.setText("No surface there: click on the flame (Esc cancels).");
      return;
    }
    controller.saveUndoPoint();
    // just in front of the surface: a little more than the globe's size, at least 3% of the view's width
    double off = Math.max(g.getSize() * 2.5, 0.03 * viewWidth());
    g.setX(round5(hit[0] + hit[3] * off));
    g.setY(round5(hit[1] + hit[4] * off));
    g.setZ(round5(hit[2] + hit[5] * off));
    endPlacing(null);
    refreshControls();
    rerender(true);
  }

  private static double round5(double v) {
    return Math.round(v * 1e5) / 1e5;
  }

  private void chooseColor() {
    LightGlobe g = selected();
    if (g == null) {
      return;
    }
    Color c = JColorChooser.showDialog(this, "Globe colour", new Color(Tools.roundColor(255.0 * g.getRed()), Tools.roundColor(255.0 * g.getGreen()), Tools.roundColor(255.0 * g.getBlue())));
    if (c != null) {
      controller.saveUndoPoint();
      g.setRed(c.getRed() / 255.0);
      g.setGreen(c.getGreen() / 255.0);
      g.setBlue(c.getBlue() / 255.0);
      refreshControls();
      controller.refreshFlameImage(true, false, 1, true, true);
    }
  }
}
