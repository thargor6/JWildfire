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
package org.jwildfire.create.tina.render;

import static org.jwildfire.base.mathlib.MathLib.EPSILON;
import static org.jwildfire.base.mathlib.MathLib.M_2PI;
import static org.jwildfire.base.mathlib.MathLib.M_PI;
import static org.jwildfire.base.mathlib.MathLib.cos;
import static org.jwildfire.base.mathlib.MathLib.exp;
import static org.jwildfire.base.mathlib.MathLib.fabs;
import static org.jwildfire.base.mathlib.MathLib.log;
import static org.jwildfire.base.mathlib.MathLib.sin;
import static org.jwildfire.base.mathlib.MathLib.sqrt;

import java.util.List;

import org.jwildfire.base.Tools;
import org.jwildfire.base.mathlib.MathLib;
import org.jwildfire.create.tina.base.Constants;
import org.jwildfire.create.tina.base.DrawMode;
import org.jwildfire.create.tina.base.Flame;
import org.jwildfire.create.tina.base.Layer;
import org.jwildfire.create.tina.base.PostSymmetryType;
import org.jwildfire.create.tina.base.TrailMode;
import org.jwildfire.create.tina.base.XForm;
import org.jwildfire.create.tina.base.XYZPoint;
import org.jwildfire.create.tina.base.XYZProjectedPoint;
import org.jwildfire.create.tina.base.solidrender.ShadowType;
import org.jwildfire.create.tina.random.AbstractRandomGenerator;
import org.jwildfire.create.tina.render.GammaCorrectionFilter.HSLRGBConverter;
import org.jwildfire.create.tina.variation.FlameTransformationContext;
import org.jwildfire.create.tina.variation.Variation;

public class DefaultRenderIterationState extends RenderIterationState {

  private static final long serialVersionUID = 2L;

  protected XYZPoint affineT;
  protected XYZPoint varT;
  protected XYZPoint p;
  protected XYZPoint q;
  protected XForm xf;
  protected final XYZProjectedPoint prj;
  protected PointProjector projector;
  protected final boolean solidRendering;
  protected TrailPlotter trailPlotter;

  public DefaultRenderIterationState(AbstractRenderThread pRenderThread, FlameRenderer pRenderer, RenderPacket pPacket, Layer pLayer, FlameTransformationContext pCtx, AbstractRandomGenerator pRandGen, boolean pUsePlotBuffer) {
    super(pRenderThread, pRenderer, pPacket, pLayer, pCtx, pRandGen);
    plotBuffer = initPlotBuffer(pUsePlotBuffer ? (RenderMode.PRODUCTION.equals(pRenderer.getRenderInfo().getRenderMode()) ? Tools.PLOT_BUFFER_SIZE : Tools.PLOT_BUFFER_SIZE / 2) : 1);
    solidRendering = flame.getSolidRenderSettings().isSolidRenderingEnabled();
    projector = new DefaultPointProjector();

    boolean withLightmaps = ShadowType.areShadowsEnabled(flame.getSolidRenderSettings().getShadowType());
    prj = new XYZProjectedPoint(withLightmaps ? flame.getSolidRenderSettings().getLights().size() : 0);

    Flame flame = pPacket.getFlame();
    if (flame.getTrailMode() != null && flame.getTrailMode() != TrailMode.OFF) {
      trailPlotter = new TrailPlotter(flame);
    }
    // conformal post-map: applied to everything the post symmetry plots
    ConformalMap conformalMap = ConformalMap.create(flame, renderer.imageWidth, renderer.imageHeight);
    if (conformalMap != null) {
      projector = new ConformalMapProjector(projector, conformalMap);
    }
    RandomCopySymmetry randomCopies = null;
    switch (flame.getPostSymmetryType()) {
      case POINT: {
        if (flame.getPostSymmetryOrder() > 1) {
          int order = flame.getPostSymmetryOrder() <= 64 ? flame.getPostSymmetryOrder() : 64;
          projector = new PointSymmetryProjector(projector, order, flame.getPostSymmetryCentreX(), flame.getPostSymmetryCentreY());
        }
        break;
      }
      case DIHEDRAL: {
        int order = Math.max(1, Math.min(64, flame.getPostSymmetryOrder()));
        projector = new DihedralSymmetryProjector(projector, order, flame.getPostSymmetryCentreX(), flame.getPostSymmetryCentreY(), flame.getPostSymmetryRotation());
        break;
      }
      case X_AXIS:
        projector = new XAxisSymmetryProjector(projector, flame.getPostSymmetryDistance(), flame.getPostSymmetryCentreX(), flame.getPostSymmetryCentreY(), flame.getPostSymmetryRotation());
        break;
      case Y_AXIS:
        projector = new YAxisSymmetryProjector(projector, flame.getPostSymmetryDistance(), flame.getPostSymmetryCentreX(), flame.getPostSymmetryCentreY(), flame.getPostSymmetryRotation());
        break;
      default:
        randomCopies = RandomCopySymmetry.create(flame, renderer.imageWidth, renderer.imageHeight);
        if (randomCopies instanceof Symmetry3D) {
          projector = new Symmetry3DProjector(projector, (Symmetry3D) randomCopies);
        }
        else if (randomCopies != null) {
          projector = new RandomCopySymmetryProjector(projector, randomCopies);
        }
        break;
    }
    if (SymmetryCut.isActive(flame) && flame.getPostSymmetryType() != PostSymmetryType.NONE) {
      SymmetryCut cut = SymmetryCut.create(flame, randomCopies);
      if (cut != null) {
        projector = new SymmetryCutProjector(projector, cut);
      }
    }
  }

  public void init() {
    if (raster != null)
      raster.notifyInit(view.getLightViewCalculator());
  }

  public void preFuseIter() {
    affineT = new XYZPoint(); // affine part of the transformation
    varT = new XYZPoint(); // complete transformation
    p = new XYZPoint();
    q = new XYZPoint();
    p.x = 2.0 * randGen.random() - 1.0;
    p.y = 2.0 * randGen.random() - 1.0;
    p.z = 0.0;
    p.color = randGen.random();
    p.material = randGen.random();
    p.modGamma = 0.0;
    p.modContrast = 0.0;
    p.modSaturation = 0.0;
    p.modHue = 0.0;
    if (trailPlotter != null) {
      trailPlotter.reset();
    }

    xf = layer.getXForms().get(0);
    transformPoint();
    for (int i = 0; i <= Constants.INITIAL_ITERATIONS; i++) {
      xf = selectNextXForm(xf);
      if (xf == null) {
        xf = layer.getXForms().get(0);
        return;
      }
      transformPoint();
    }
  }

  protected XForm selectNextXForm(XForm pFrom) {
    return pFrom.getNextAppliedXFormTable()[randGen.random(Constants.NEXT_APPLIED_XFORM_TABLE_SIZE)];
  }

  public void validateState() {
    if (Double.isInfinite(p.x) || Double.isInfinite(p.y) || Double.isInfinite(p.z) || Double.isNaN(p.x) || Double.isNaN(p.y) || Double.isNaN(p.z) || xf == null) {
      preFuseIter();
    }
  }

  public void iterateNext() {
    if (layer.getDensity() < 1 && randGen.random() > layer.getDensity()*layer.getDensity())
      return;
    xf = selectNextXForm(xf);
    if (trailPlotter != null && trailPlotter.needsSource()) {
      trailPlotter.setSource(p);
    }
    transformPoint();
    if (xf.getDrawMode() == DrawMode.HIDDEN)
      return;
    else if ((xf.getDrawMode() == DrawMode.OPAQUE) && (randGen.random() > xf.getOpacity()))
      return;
    List<XForm> finalXForms = layer.getFinalXForms();
    if (finalXForms.size() > 0) {
      applyFinalTransforms(finalXForms);
    }
    else {
      applyEmptyFinalTransform();
    }
    if (trailPlotter != null) {
      trailPlotter.plot(q, xf, p, finalXForms);
    }
    else {
      projector.projectPoint(q);
    }
  }

  public void iterateNext(List<RenderSlice> pSlices) {
    if (layer.getDensity() < 1 && randGen.random() > layer.getDensity()*layer.getDensity())
      return;
    int nextXForm = randGen.random(Constants.NEXT_APPLIED_XFORM_TABLE_SIZE);
    xf = xf.getNextAppliedXFormTable()[nextXForm];
    if (xf == null) {
      return;
    }
    transformPoint();
    if (xf.getDrawMode() == DrawMode.HIDDEN)
      return;
    else if ((xf.getDrawMode() == DrawMode.OPAQUE) && (randGen.random() > xf.getOpacity()))
      return;
    List<XForm> finalXForms = layer.getFinalXForms();
    if (finalXForms.size() > 0) {
      applyFinalTransforms(finalXForms);
    }
    else {
      applyEmptyFinalTransform();
    }

    if (setupSliceRaster(q, pSlices)) {
      projector.projectPoint(q);
    }
  }

  private boolean setupSliceRaster(XYZPoint pPoint, List<RenderSlice> pSlices) {
    int sliceIdx = getSliceIndex(pPoint, pSlices, 0);
    if (sliceIdx >= 0) {
      raster = pSlices.get(sliceIdx).getRaster();
      return true;
    }
    else {
      raster = null;
      return false;
    }
  }

  private int getSliceIndex(XYZPoint pPoint, List<RenderSlice> pSlices, int pStartIndex) {
    double value = pPoint.z;
    for (int i = pStartIndex; i < pSlices.size(); i++) {
      RenderSlice slice = pSlices.get(i);
      if (value >= slice.getZmin() && value < slice.getZmax()) {
        return i;
      }
    }
    return -1;
  }

  protected void applyEmptyFinalTransform() {
    q.assign(p);
  }

  protected void applyFinalTransforms(List<XForm> finalXForms) {
    finalXForms.get(0).transformPoint(ctx, affineT, varT, p, q);
    for (int i = 1; i < finalXForms.size(); i++) {
      finalXForms.get(i).transformPoint(ctx, affineT, varT, q, q);
    }
  }

  protected void transformPoint() {
    xf.transformPoint(ctx, affineT, varT, p, p);
  }

  protected double plotRed, plotGreen, plotBlue, plotContribution;
  protected double dimishZRed = flame.getDimishZRed();
  protected double dimishZGreen = flame.getDimishZGreen();
  protected double  dimishZBlue = flame.getDimishZBlue();

  protected int plotBufferIdx = 0;

  protected PlotSample[] plotBuffer;

  protected int shadowMapPlotBufferIdx[] = initShadowMapPlotBufferIdx();
  protected PlotSample[][] shadowMapPlotBuffer = initShadowMapPlotBuffer();
  // the light globes' shadow maps: every point, in the flame's own coordinates (GlobeShadowCalculator)
  protected int globeShadowPlotBufferIdx = 0;
  protected PlotSample[] globeShadowPlotBuffer = initGlobeShadowPlotBuffer();

  private PlotSample[] initGlobeShadowPlotBuffer() {
    if (flame.isWithGlobeShadows()) {
      PlotSample[] res = new PlotSample[Tools.PLOT_BUFFER_SIZE];
      for (int j = 0; j < res.length; j++) {
        res[j] = new PlotSample();
      }
      return res;
    }
    return null;
  }

  protected void applyGlobeShadowSamplesToRaster() {
    raster.addGlobeShadowSamples(globeShadowPlotBuffer, globeShadowPlotBufferIdx);
    globeShadowPlotBufferIdx = 0;
  }

  protected double lerp(double a, double b, double t) {
    return (1 - t) * a + t * b;
  }

  protected void plotPoint(int screenX, int screenY, double rawX, double rawY, double dzIntensity, double lIntensity, XYZPoint origin) {
    plotRed = origin.redColor;
    plotGreen = origin.greenColor;
    plotBlue = origin.blueColor;
    
    dimishZRed = flame.getDimishZRed();
    dimishZGreen = flame.getDimishZGreen();
    dimishZBlue = flame.getDimishZBlue();

    if (!solidRendering)
      transformPlotColor(p);
    double finalRed = lerp(dimishZRed, plotRed,  dzIntensity) * lIntensity;
    double finalGreen = lerp(dimishZGreen, plotGreen,  dzIntensity) * lIntensity;
    double finalBlue = lerp(dimishZBlue, plotBlue,  dzIntensity) * lIntensity;
    plotBuffer[plotBufferIdx++].set(screenX, screenY, finalRed, finalGreen, finalBlue, rawX, rawY, prj.z * view.bws, p.material, prj.dofDist, origin.x, origin.y, origin.z, p.receiveOnlyShadows);
    if (plotBufferIdx >= plotBuffer.length) {
      applySamplesToRaster();
    }
    if (observers != null && observers.size() > 0) {
      for (IterationObserver observer : observers) {
        observer.notifyIterationFinished(renderThread, screenX, screenY, prj, q.x, q.y, q.z, finalRed, finalGreen, finalBlue);
      }
    }
  }

  private PlotSample[][] initShadowMapPlotBuffer() {
    if (flame.isWithShadows()) {
      PlotSample[][] res = new PlotSample[flame.getSolidRenderSettings().getLights().size()][];
      for (int i = 0; i < flame.getSolidRenderSettings().getLights().size(); i++) {
        if (flame.getSolidRenderSettings().getLights().get(i).isCastShadows()) {
          res[i] = new PlotSample[Tools.PLOT_BUFFER_SIZE];
          for (int j = 0; j < res[i].length; j++) {
            res[i][j] = new PlotSample();
          }
        }
        else {
          res[i] = null;
        }
      }
      return res;
    }
    else {
      return new PlotSample[0][];
    }
  }

  private int[] initShadowMapPlotBufferIdx() {
    if (flame.isWithShadows()) {
      return new int[flame.getSolidRenderSettings().getLights().size()];
    }
    else {
      return new int[0];
    }
  }

  protected void applySamplesToRaster() {
    raster.addSamples(plotBuffer, plotBufferIdx);
    plotBufferIdx = 0;
  }

  private PlotSample[] initPlotBuffer(int pSize) {
    PlotSample[] res = new PlotSample[pSize];
    for (int i = 0; i < res.length; i++) {
      res[i] = new PlotSample();
    }
    return res;
  }

  protected void transformPlotColor(XYZPoint p) {
    if (fabs(p.modGamma) > EPSILON) {
      double gamma = 4.2 / (4.2 - p.modGamma);
      double alpha = plotRed * 0.299 + plotGreen * 0.588 + plotBlue * 0.113;
      if (alpha > EPSILON) {
        double modAlpha = Math.pow(alpha, gamma);
        plotRed *= modAlpha / alpha;
        plotGreen *= modAlpha / alpha;
        plotBlue *= modAlpha / alpha;
      }
    }
    if (fabs(p.modContrast) > EPSILON) {
      double gamma = 1.2 / (1.2 - p.modContrast * 0.5);
      plotRed = (plotRed - 127.5) * gamma + 127.5;
      plotGreen = (plotGreen - 127.5) * gamma + 127.5;
      plotBlue = (plotBlue - 127.5) * gamma + 127.5;
    }
    if (fabs(p.modSaturation) > EPSILON) {
      double avg = plotRed * 0.299 + plotGreen * 0.588 + plotBlue * 0.113;
      plotRed += (plotRed - avg) * p.modSaturation;
      plotGreen += (plotGreen - avg) * p.modSaturation;
      plotBlue += (plotBlue - avg) * p.modSaturation;
    }
    if (fabs(p.modHue) > EPSILON) {
      hslrgbConverter.fromRgb(plotRed / MathLib.C_255, plotGreen / MathLib.C_255, plotBlue / MathLib.C_255);
      hslrgbConverter.fromHsl(hslrgbConverter.getHue() + p.modHue, hslrgbConverter.getSaturation(), hslrgbConverter.getLuminosity());
      plotRed = Tools.roundColor(hslrgbConverter.getRed() * MathLib.C_255);
      plotGreen = Tools.roundColor(hslrgbConverter.getGreen() * MathLib.C_255);
      plotBlue = Tools.roundColor(hslrgbConverter.getBlue() * MathLib.C_255);
    }
  }

  HSLRGBConverter hslrgbConverter = new HSLRGBConverter();

  public interface PointProjector {
    void projectPoint(XYZPoint q);
  }

  public abstract class AxisSymmetryProjector implements PointProjector {
    protected final PointProjector parent;
    protected final double distance;
    protected final double centreX;
    protected final double centreY;
    protected final double rotation;
    protected final XYZPoint a;
    protected final XYZPoint b;
    protected final double sina, cosa;
    protected final double halve_dist;
    protected final boolean doRotate;

    public AxisSymmetryProjector(PointProjector pParent, double pDistance, double pCentreX, double pCentreY, double pRotation) {
      parent = pParent;
      distance = pDistance;
      centreX = pCentreX;
      centreY = pCentreY;
      rotation = pRotation;
      a = new XYZPoint();
      b = new XYZPoint();

      double a = rotation * M_2PI / 180.0 / 2.0;
      doRotate = fabs(a) > EPSILON;

      sina = sin(a);
      cosa = cos(a);
      halve_dist = distance / 2.0;
    }
  }

  public class XAxisSymmetryProjector extends AxisSymmetryProjector implements PointProjector {

    public XAxisSymmetryProjector(PointProjector pParent, double pDistance, double pCentreX, double pCentreY, double pRotation) {
      super(pParent, pDistance, pCentreX, pCentreY, pRotation);
    }

    @Override
    public void projectPoint(XYZPoint q) {
      if (q.doHide)
        return;
      a.assign(q);
      b.assign(q);
      double dx, dy;
      dx = q.x - centreX;
      a.x = centreX + dx + halve_dist;
      b.x = centreX - dx - halve_dist;
      if (doRotate) {
        dx = a.x - centreX;
        dy = a.y - centreY;
        a.x = centreX + dx * cosa + dy * sina;
        a.y = centreY + dy * cosa - dx * sina;

        dx = b.x - centreX;
        dy = b.y - centreY;
        b.x = centreX + dx * cosa - dy * sina;
        b.y = centreY + dy * cosa + dx * sina;
      }

      parent.projectPoint(a);
      parent.projectPoint(b);
    }

  }

  public class YAxisSymmetryProjector extends AxisSymmetryProjector implements PointProjector {

    public YAxisSymmetryProjector(PointProjector pParent, double pDistance, double pCentreX, double pCentreY, double pRotation) {
      super(pParent, pDistance, pCentreX, pCentreY, pRotation);
    }

    @Override
    public void projectPoint(XYZPoint q) {
      if (q.doHide)
        return;
      a.assign(q);
      b.assign(q);
      double dx, dy;
      dy = q.y - centreY;
      a.y = centreY + dy + halve_dist;
      b.y = centreY - dy - halve_dist;
      if (doRotate) {
        dx = a.x - centreX;
        dy = a.y - centreY;
        a.x = centreX + dx * cosa + dy * sina;
        a.y = centreY + dy * cosa - dx * sina;

        dx = b.x - centreX;
        dy = b.y - centreY;
        b.x = centreX + dx * cosa - dy * sina;
        b.y = centreY + dy * cosa + dx * sina;
      }

      parent.projectPoint(a);
      parent.projectPoint(b);
    }

  }

  public static class PointSymmetryProjector implements PointProjector {
    private final PointProjector parent;
    private final double centreX, centreY;
    private final int order;
    private final double sina[], cosa[];
    private final XYZPoint ps;

    public PointSymmetryProjector(PointProjector pParent, int pOrder, double pCentreX, double pCentreY) {
      parent = pParent;
      order = pOrder >= 1 ? pOrder : 1;
      centreX = pCentreX;
      centreY = pCentreY;
      ps = new XYZPoint();
      sina = new double[order];
      cosa = new double[order];
      double da = M_2PI / (double) order;
      double angle = 0.0;
      for (int i = 0; i < order; i++) {
        sina[i] = sin(angle);
        cosa[i] = cos(angle);
        angle += da;
      }
    }

    @Override
    public void projectPoint(XYZPoint q) {
      if (q.doHide)
        return;
      double dx = q.x - centreX;
      double dy = q.y - centreY;
      parent.projectPoint(q);
      for (int i = 0; i < order; i++) {
        ps.assign(q);
        ps.x = centreX + dx * cosa[i] + dy * sina[i];
        ps.y = centreY + dy * cosa[i] - dx * sina[i];
        parent.projectPoint(ps);
      }
    }
  }

  /**
   * Trail mode: lines between the points of the chaos game, drawn as random points along them. Lines are built
   * after final transforms (MOTION: through them), before the camera and post symmetry, so they are seen in
   * perspective and copied by post symmetry like everything else. Colours run along each line from the colour
   * of its start to the colour of its end; Tail and Fade work on the line parameter t (t = 1 at the new point).
   */
  public class TrailPlotter {
    private static final int HISTORY = 65;
    private final TrailMode mode;
    private final int samples;
    private final double maxLength2;
    private final double tail;
    private final double fade;
    private final boolean points;
    private final double param1, param2;
    private final int chordStep;
    // the last plotted points, newest at histPos
    private final XYZPoint[] hist = new XYZPoint[HISTORY];
    private int histPos = -1, histCount = 0;
    private final XYZPoint s = new XYZPoint();
    private final XYZPoint anchor = new XYZPoint();
    // MOTION
    private final XYZPoint motionSrc = new XYZPoint();
    private final XYZPoint mA = new XYZPoint(), mV = new XYZPoint(), mOut = new XYZPoint(), mFin = new XYZPoint(), mFinA = new XYZPoint(), mFinV = new XYZPoint();
    private boolean motionSrcValid;

    public TrailPlotter(Flame pFlame) {
      mode = pFlame.getTrailMode();
      samples = Flame.clampTrailSamples(pFlame.getTrailSamples());
      double ml = pFlame.getTrailMaxLength();
      maxLength2 = ml > 0.0 ? ml * ml : -1.0;
      double t = pFlame.getTrailTail();
      tail = t < 0.0 ? 0.0 : (t > 1.0 ? 1.0 : t);
      double f = pFlame.getTrailFade();
      fade = f < 0.0 ? 0.0 : (f > 1.0 ? 1.0 : f);
      points = pFlame.isTrailPoints();
      param1 = pFlame.getTrailParam1();
      param2 = pFlame.getTrailParam2();
      int n = (int) Math.round(param1);
      chordStep = n < 1 ? 1 : (n > HISTORY - 1 ? HISTORY - 1 : n);
      for (int i = 0; i < HISTORY; i++) {
        hist[i] = new XYZPoint();
      }
      anchor.x = param1;
      anchor.y = param2;
      anchor.z = 0.0;
    }

    public void reset() {
      histCount = 0;
      motionSrcValid = false;
    }

    /** MOTION needs the point before its xform: called before the xform is applied */
    public boolean needsSource() {
      return mode == TrailMode.MOTION;
    }

    public void setSource(XYZPoint pSrc) {
      motionSrc.assign(pSrc);
      motionSrcValid = !pSrc.isNaN();
    }

    /** the k-th last plotted point, k = 1 the last one; null if there is none */
    private XYZPoint back(int k) {
      if (k > histCount) {
        return null;
      }
      int i = histPos - (k - 1);
      if (i < 0) {
        i += HISTORY;
      }
      return hist[i];
    }

    private boolean tooLong(XYZPoint a, XYZPoint b) {
      if (maxLength2 < 0.0) {
        return false;
      }
      double dx = b.x - a.x, dy = b.y - a.y, dz = b.z - a.z;
      return dx * dx + dy * dy + dz * dz > maxLength2;
    }

    private double nextT() {
      return 1.0 - tail * randGen.random();
    }

    /** plots s at (x, y, z) with the colour between a (t = 0) and b (t = 1), faded */
    private void emit(XYZPoint q, double x, double y, double z, double t, XYZPoint a, XYZPoint b) {
      double w = 1.0 - fade * (1.0 - t);
      s.assign(q);
      s.x = x;
      s.y = y;
      s.z = z;
      s.redColor = w * (a.redColor + t * (b.redColor - a.redColor));
      s.greenColor = w * (a.greenColor + t * (b.greenColor - a.greenColor));
      s.blueColor = w * (a.blueColor + t * (b.blueColor - a.blueColor));
      s.color = a.color + t * (b.color - a.color);
      projector.projectPoint(s);
    }

    private void line(XYZPoint q, XYZPoint a, XYZPoint b) {
      double dx = b.x - a.x, dy = b.y - a.y, dz = b.z - a.z;
      for (int i = 0; i < samples; i++) {
        double t = nextT();
        emit(q, a.x + t * dx, a.y + t * dy, a.z + t * dz, t, a, b);
      }
    }

    public void plot(XYZPoint q, XForm pXForm, XYZPoint pDst, List<XForm> pFinalXForms) {
      if (q.doHide || q.isNaN()) {
        histCount = 0;
        return;
      }
      XYZPoint last = back(1);
      switch (mode) {
        case LINES:
          if (last != null && !tooLong(last, q)) {
            line(q, last, q);
          }
          break;
        case CHORDS: {
          XYZPoint from = back(chordStep);
          if (from != null && !tooLong(from, q)) {
            line(q, from, q);
          }
          break;
        }
        case RAYS:
          anchor.redColor = q.redColor;
          anchor.greenColor = q.greenColor;
          anchor.blueColor = q.blueColor;
          anchor.color = q.color;
          if (!tooLong(anchor, q)) {
            line(q, anchor, q);
          }
          break;
        case CURVES:
          if (last != null && !tooLong(last, q)) {
            curve(q, back(2), last);
          }
          break;
        case ARCS:
          if (last != null && !tooLong(last, q)) {
            arc(q, last);
          }
          break;
        case RIBBONS:
          if (last != null && !tooLong(last, q)) {
            ribbon(q, last);
          }
          break;
        case MOTION:
          if (motionSrcValid && last != null && pXForm != null) {
            motion(q, last, pXForm, pDst, pFinalXForms);
          }
          break;
        default:
          break;
      }
      if (points) {
        projector.projectPoint(q);
      }
      histPos = (histPos + 1) % HISTORY;
      hist[histPos].assign(q);
      if (histCount < HISTORY) {
        histCount++;
      }
    }

    /** cardinal spline from p1 to p2; p0 = the point before p1 (or p1), p3 extrapolated past p2 */
    private void curve(XYZPoint p2, XYZPoint p0, XYZPoint p1) {
      if (p0 == null) {
        p0 = p1;
      }
      double tension = param1 < 0.0 ? 0.0 : (param1 > 1.0 ? 1.0 : param1);
      double k = 0.5 * (1.0 - tension);
      // tangents: at p1 from p0 to p2, at p2 continuing the step (p3 = 2 p2 - p1)
      double m1x = k * (p2.x - p0.x), m1y = k * (p2.y - p0.y), m1z = k * (p2.z - p0.z);
      double m2x = k * 2.0 * (p2.x - p1.x), m2y = k * 2.0 * (p2.y - p1.y), m2z = k * 2.0 * (p2.z - p1.z);
      for (int i = 0; i < samples; i++) {
        double t = nextT();
        double t2 = t * t, t3 = t2 * t;
        double h00 = 2 * t3 - 3 * t2 + 1, h10 = t3 - 2 * t2 + t, h01 = -2 * t3 + 3 * t2, h11 = t3 - t2;
        emit(p2, h00 * p1.x + h10 * m1x + h01 * p2.x + h11 * m2x, h00 * p1.y + h10 * m1y + h01 * p2.y + h11 * m2y,
            h00 * p1.z + h10 * m1z + h01 * p2.z + h11 * m2z, t, p1, p2);
      }
    }

    /** quadratic Bezier from a to b with the control point pushed sideways by bend * length */
    private void arc(XYZPoint b, XYZPoint a) {
      double dx = b.x - a.x, dy = b.y - a.y;
      double cx = 0.5 * (a.x + b.x) - param1 * dy, cy = 0.5 * (a.y + b.y) + param1 * dx;
      for (int i = 0; i < samples; i++) {
        double t = nextT(), u = 1.0 - t;
        emit(b, u * u * a.x + 2 * u * t * cx + t * t * b.x, u * u * a.y + 2 * u * t * cy + t * t * b.y, a.z + t * (b.z - a.z), t, a, b);
      }
    }

    /** a line with width: points spread across it, narrowing to the ends with taper */
    private void ribbon(XYZPoint b, XYZPoint a) {
      double dx = b.x - a.x, dy = b.y - a.y, dz = b.z - a.z;
      double len = Math.sqrt(dx * dx + dy * dy);
      double nx = len > 1.0e-12 ? -dy / len : 0.0, ny = len > 1.0e-12 ? dx / len : 0.0;
      double taper = param2 < 0.0 ? 0.0 : (param2 > 1.0 ? 1.0 : param2);
      for (int i = 0; i < samples; i++) {
        double t = nextT();
        double profile = 1.0 - taper + taper * Math.sin(Math.PI * t);
        double off = (randGen.random() - 0.5) * param1 * profile;
        emit(b, a.x + t * dx + off * nx, a.y + t * dy + off * ny, a.z + t * dz, t, a, b);
      }
    }

    /**
     * The xform applied with strength t: the affine part blended from the identity, the normal variations
     * with amount * t plus (1 - t) of the affine point, the post affine part blended from the identity, then
     * the final xforms. Pre and post variations are left out of the in-between points; the path is corrected
     * so that it still ends exactly at the new point.
     */
    private void motion(XYZPoint q, XYZPoint last, XForm pXForm, XYZPoint pDst, List<XForm> pFinalXForms) {
      double[] aff = pXForm.getXYAffine(), post = pXForm.getXYPostAffine();
      // end point of the approximation, to correct the path so that it ends at the real point
      partial(pXForm, aff, post, 1.0, mOut);
      double ex = pDst.x - mOut.x, ey = pDst.y - mOut.y, ez = pDst.z - mOut.z;
      if (Double.isNaN(ex) || Double.isNaN(ey) || Double.isNaN(ez)) {
        return;
      }
      for (int i = 0; i < samples; i++) {
        double t = nextT();
        partial(pXForm, aff, post, t, mOut);
        mOut.x += t * ex;
        mOut.y += t * ey;
        mOut.z += t * ez;
        if (pFinalXForms != null && pFinalXForms.size() > 0) {
          mOut.doHide = false;
          pFinalXForms.get(0).transformPoint(ctx, mFinA, mFinV, mOut, mFin);
          for (int k = 1; k < pFinalXForms.size(); k++) {
            pFinalXForms.get(k).transformPoint(ctx, mFinA, mFinV, mFin, mFin);
          }
        }
        else {
          mFin.assign(mOut);
        }
        if (mFin.isNaN() || mFin.doHide) {
          continue;
        }
        if (maxLength2 >= 0.0 && tooLong(last, mFin) && tooLong(q, mFin)) {
          continue;
        }
        emit(q, mFin.x, mFin.y, mFin.z, t, last, q);
      }
    }

    private void partial(XForm pXForm, double[] aff, double[] post, double t, XYZPoint pOut) {
      XYZPoint src = motionSrc;
      double ax = aff[0] * src.x + aff[2] * src.y + aff[4];
      double ay = aff[1] * src.x + aff[3] * src.y + aff[5];
      mA.clear();
      mA.x = src.x + t * (ax - src.x);
      mA.y = src.y + t * (ay - src.y);
      mA.z = src.z;
      mA.color = src.color;
      mV.clear();
      boolean any = false;
      for (int i = 0; i < pXForm.getVariationCount(); i++) {
        Variation v = pXForm.getVariation(i);
        if (v.getPriority() == 0) {
          v.getFunc().transform(ctx, pXForm, mA, mV, t * v.getAmount());
          any = true;
        }
      }
      double vx, vy, vz;
      if (any) {
        vx = mV.x + (1.0 - t) * mA.x;
        vy = mV.y + (1.0 - t) * mA.y;
        vz = mV.z + (1.0 - t) * mA.z;
      }
      else {
        vx = mA.x;
        vy = mA.y;
        vz = mA.z;
      }
      double px = post[0] * vx + post[2] * vy + post[4];
      double py = post[1] * vx + post[3] * vy + post[5];
      pOut.clear();
      pOut.x = vx + t * (px - vx);
      pOut.y = vy + t * (py - vy);
      pOut.z = vz;
      pOut.color = src.color;
    }
  }

  /** wallpaper groups: each point is plotted as random symmetric copies that can land in the view */
  /** post symmetry cut: passes on only the points inside the cut region (SymmetryCut) */
  public static class SymmetryCutProjector implements PointProjector {
    private final PointProjector parent;
    private final SymmetryCut cut;

    public SymmetryCutProjector(PointProjector pParent, SymmetryCut pCut) {
      parent = pParent;
      cut = pCut;
    }

    @Override
    public void projectPoint(XYZPoint q) {
      if (q.doHide || !cut.keep(q.x, q.y))
        return;
      parent.projectPoint(q);
    }
  }

  /** dihedral symmetry D_n: n rotations and n mirrors (at pMirror + k 180 / n degrees) about the centre */
  public static class DihedralSymmetryProjector implements PointProjector {
    private final PointProjector parent;
    private final double centreX, centreY;
    private final int order;
    private final double[] cosa, sina;
    private final double c2, s2;
    private final XYZPoint ps = new XYZPoint();

    public DihedralSymmetryProjector(PointProjector pParent, int pOrder, double pCentreX, double pCentreY, double pMirror) {
      parent = pParent;
      order = pOrder >= 1 ? pOrder : 1;
      centreX = pCentreX;
      centreY = pCentreY;
      cosa = new double[order];
      sina = new double[order];
      for (int i = 0; i < order; i++) {
        double a = 2.0 * Math.PI * i / order;
        cosa[i] = Math.cos(a);
        sina[i] = Math.sin(a);
      }
      double m = Math.toRadians(2.0 * pMirror);
      c2 = Math.cos(m);
      s2 = Math.sin(m);
    }

    @Override
    public void projectPoint(XYZPoint q) {
      if (q.doHide)
        return;
      double dx = q.x - centreX, dy = q.y - centreY;
      // the mirror image in the first mirror
      double mx = c2 * dx + s2 * dy, my = s2 * dx - c2 * dy;
      for (int i = 0; i < order; i++) {
        ps.assign(q);
        ps.x = centreX + cosa[i] * dx - sina[i] * dy;
        ps.y = centreY + sina[i] * dx + cosa[i] * dy;
        parent.projectPoint(ps);
        ps.assign(q);
        ps.x = centreX + cosa[i] * mx - sina[i] * my;
        ps.y = centreY + sina[i] * mx + cosa[i] * my;
        parent.projectPoint(ps);
      }
    }
  }

  /** conformal post-map: moves every plotted point (x, y; z is kept); Droste and log plot several copies */
  public class ConformalMapProjector implements PointProjector {
    private final PointProjector parent;
    private final ConformalMap map;
    private final XYZPoint ps = new XYZPoint();
    private final double[] xy;

    public ConformalMapProjector(PointProjector pParent, ConformalMap pMap) {
      parent = pParent;
      map = pMap;
      xy = new double[2 * Math.max(1, pMap.maxCopies())];
    }

    @Override
    public void projectPoint(XYZPoint q) {
      if (q.doHide) {
        return;
      }
      int n = map.mapAll(q.x, q.y, randGen, xy);
      for (int i = 0; i < n; i++) {
        ps.assign(q);
        ps.x = xy[2 * i];
        ps.y = xy[2 * i + 1];
        parent.projectPoint(ps);
      }
    }
  }

  /** space and polyhedral groups: each plotted point goes to one random copy in 3D */
  public class Symmetry3DProjector implements PointProjector {
    private final PointProjector parent;
    private final Symmetry3D symmetry;
    private final int plots;
    private final XYZPoint ps = new XYZPoint();
    private final double[] xyz = new double[3];

    public Symmetry3DProjector(PointProjector pParent, Symmetry3D pSymmetry) {
      parent = pParent;
      symmetry = pSymmetry;
      plots = pSymmetry.getPlotsPerSample();
    }

    @Override
    public void projectPoint(XYZPoint q) {
      if (q.doHide || !symmetry.keep(q.x, q.y, q.z))
        return;
      for (int i = 0; i < plots; i++) {
        symmetry.copy3D(q.x, q.y, q.z, randGen.random(), randGen.random(), randGen.random(), randGen.random(), xyz);
        ps.assign(q);
        ps.x = xyz[0];
        ps.y = xyz[1];
        ps.z = xyz[2];
        parent.projectPoint(ps);
      }
    }
  }

  /** wallpaper, frieze and quasiperiodic symmetry: each plotted point goes to one random copy */
  public class RandomCopySymmetryProjector implements PointProjector {
    private final PointProjector parent;
    private final RandomCopySymmetry symmetry;
    private final int plots;
    private final XYZPoint ps = new XYZPoint();
    private final double[] xy = new double[2];

    public RandomCopySymmetryProjector(PointProjector pParent, RandomCopySymmetry pSymmetry) {
      parent = pParent;
      symmetry = pSymmetry;
      plots = pSymmetry.getPlotsPerSample();
    }

    @Override
    public void projectPoint(XYZPoint q) {
      if (q.doHide)
        return;
      for (int i = 0; i < plots; i++) {
        if (!symmetry.copy(q.x, q.y, randGen.random(), randGen.random(), randGen.random(), xy)) {
          continue;
        }
        ps.assign(q);
        ps.x = xy[0];
        ps.y = xy[1];
        parent.projectPoint(ps);
      }
    }
  }

  public class DefaultPointProjector implements PointProjector {
    final XYZPoint untransformed = new XYZPoint();

    @Override
    public void projectPoint(XYZPoint q) {
      if (q.doHide)
        return;
      //untransformed.assign(q);
      untransformed.x = q.x;
      untransformed.y = q.y;
      untransformed.z = q.z;
      untransformed.redColor = q.redColor;
      untransformed.greenColor = q.greenColor;
      untransformed.blueColor = q.blueColor;

      boolean insideView = view.project(q, prj);
      if (prj.hasLight != null && !p.receiveOnlyShadows) {
        for (int i = 0; i < prj.hasLight.length; i++) {
          if (prj.hasLight[i]) {
            plotShadowMapPoint(i, prj.lightX[i], prj.lightY[i], prj.lightZ[i]);
          }
        }
      }
      // the light globes' shadow maps take every point, wherever the camera sees it
      if (globeShadowPlotBuffer != null && !p.receiveOnlyShadows && !Double.isNaN(untransformed.x) && !Double.isNaN(untransformed.y) && !Double.isNaN(untransformed.z)) {
        globeShadowPlotBuffer[globeShadowPlotBufferIdx++].set(untransformed.x, untransformed.y, untransformed.z);
        if (globeShadowPlotBufferIdx >= globeShadowPlotBuffer.length) {
          applyGlobeShadowSamplesToRaster();
        }
      }
      if (!insideView || q.isNaN())
        return;

      double rawX, rawY;
      int screenX, screenY;
      if ((flame.getAntialiasAmount() > EPSILON) && (flame.getAntialiasRadius() > EPSILON) && (randGen.random() > 1.0 - flame.getAntialiasAmount())) {
        double dr = exp(flame.getAntialiasRadius() * sqrt(-log(randGen.random()))) - 1.0;
        double da = randGen.random() * 2.0 * M_PI;
        rawX = view.bws * prj.x + dr * cos(da);
        screenX = (int) (rawX + 0.5);
        if (screenX < 0 || screenX >= renderer.rasterWidth)
          return;
        rawY = view.bhs * prj.y + dr * sin(da);
        screenY = (int) (rawY + 0.5);
        if (screenY < 0 || screenY >= renderer.rasterHeight)
          return;
      }
      else {
        rawX = view.bws * prj.x;
        screenX = (int) (rawX + 0.5);
        if (screenX < 0 || screenX >= renderer.rasterWidth)
          return;
        rawY = view.bhs * prj.y;
        screenY = (int) (rawY + 0.5);
        if (screenY < 0 || screenY >= renderer.rasterHeight)
          return;
      }
      plotPoint(screenX, screenY, rawX, rawY, prj.intensity, layer.getWeight(), untransformed);
    }

    private void plotShadowMapPoint(int i, double x, double y, double z) {
      shadowMapPlotBuffer[i][shadowMapPlotBufferIdx[i]++].set(x, y, z);
      if (shadowMapPlotBufferIdx[i] >= shadowMapPlotBuffer[i].length) {
        applyShadowMapSamplesToRaster(i);
      }
    }

    private void applyShadowMapSamplesToRaster(int idx) {
      raster.addShadowMapSamples(idx, shadowMapPlotBuffer[idx], shadowMapPlotBufferIdx[idx]);
      shadowMapPlotBufferIdx[idx] = 0;
    }
  }

  public void cleanup() {
    if (plotBufferIdx > 0) {
      applySamplesToRaster();
    }
    if (globeShadowPlotBuffer != null && globeShadowPlotBufferIdx > 0) {
      applyGlobeShadowSamplesToRaster();
    }
  }
}
