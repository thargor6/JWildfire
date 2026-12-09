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
package org.jwildfire.create.tina.swing;

import java.awt.Color;
import java.io.File;
import java.util.ArrayList;
import java.util.List;

import javax.swing.ImageIcon;
import javax.swing.JColorChooser;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSlider;
import javax.swing.JTabbedPane;
import javax.swing.event.ChangeEvent;

import org.jwildfire.base.Prefs;
import org.jwildfire.base.Tools;
import org.jwildfire.base.mathlib.MathLib;
import org.jwildfire.create.tina.animate.AnimationService;
import org.jwildfire.create.tina.base.BGColorType;
import org.jwildfire.create.tina.base.Flame;
import org.jwildfire.create.tina.base.PostSymmetryFamily;
import org.jwildfire.create.tina.base.PostSymmetryType;
import org.jwildfire.create.tina.base.ConformalMapType;
import org.jwildfire.create.tina.base.ContourLineColor;
import org.jwildfire.create.tina.base.ContourMode;
import org.jwildfire.create.tina.base.TrailMode;
import org.jwildfire.create.tina.base.Stereo3dColor;
import org.jwildfire.create.tina.base.Stereo3dMode;
import org.jwildfire.create.tina.base.Stereo3dPreview;
import org.jwildfire.create.tina.base.ZBufferFilename;
import org.jwildfire.create.tina.base.motion.MotionCurve;
import org.jwildfire.create.tina.base.solidrender.DistantLight;
import org.jwildfire.create.tina.base.solidrender.LightDiffFunc;
import org.jwildfire.create.tina.base.solidrender.MaterialSettings;
import org.jwildfire.create.tina.base.solidrender.ReflectionMapping;
import org.jwildfire.create.tina.base.solidrender.ShadowType;
import org.jwildfire.create.tina.base.solidrender.SolidRenderSettings;
import org.jwildfire.create.tina.palette.RGBColor;
import org.jwildfire.create.tina.randomgradient.AllRandomGradientGenerator;
import org.jwildfire.create.tina.render.GammaCorrectionFilter;
import org.jwildfire.create.tina.render.RenderMode;
import org.jwildfire.create.tina.render.denoiser.AIPostDenoiserFactory;
import org.jwildfire.create.tina.render.denoiser.AIPostDenoiserType;
import org.jwildfire.create.tina.render.dof.DOFBlurShapeType;
import org.jwildfire.create.tina.render.filter.FilterKernelType;
import org.jwildfire.create.tina.render.filter.FilteringType;
import org.jwildfire.create.tina.variation.RessourceManager;
import org.jwildfire.image.SimpleImage;
import org.jwildfire.image.WFImage;
import org.jwildfire.swing.ImageFileChooser;

import com.l2fprod.common.beans.editor.FilePropertyEditor;
import com.l2fprod.common.util.ResourceManager;

public class FlameControlsDelegate extends AbstractControlsDelegate {
  private final List<DOFParamControl> dofParamControls;

  private static class DOFParamControl {
    private final JWFNumberField editField;
    private final JSlider slider;
    private final JLabel label;

    public DOFParamControl(JWFNumberField pEditField, JSlider pSlider, JLabel pLabel) {
      editField = pEditField;
      slider = pSlider;
      label = pLabel;
    }

    public void setVisible(boolean pVisible) {
      editField.setVisible(pVisible);
      slider.setVisible(pVisible);
      label.setVisible(pVisible);
    }

    public void setLabel(String pLabel) {
      label.setText(pLabel);
    }

  }

  public FlameControlsDelegate(TinaController pOwner, TinaControllerData pData, JPanel pRootPanel) {
    super(pOwner, pData, pRootPanel, true);
    dofParamControls = initDofParamControls(pData);
  }

  private List<DOFParamControl> initDofParamControls(TinaControllerData pData) {
    List<DOFParamControl> res = new ArrayList<DOFParamControl>();
    res.add(new DOFParamControl(pData.dofDOFParam1REd, pData.dofDOFParam1Slider, pData.dofDOFParam1Lbl));
    res.add(new DOFParamControl(pData.dofDOFParam2REd, pData.dofDOFParam2Slider, pData.dofDOFParam2Lbl));
    res.add(new DOFParamControl(pData.dofDOFParam3REd, pData.dofDOFParam3Slider, pData.dofDOFParam3Lbl));
    res.add(new DOFParamControl(pData.dofDOFParam4REd, pData.dofDOFParam4Slider, pData.dofDOFParam4Lbl));
    res.add(new DOFParamControl(pData.dofDOFParam5REd, pData.dofDOFParam5Slider, pData.dofDOFParam5Lbl));
    res.add(new DOFParamControl(pData.dofDOFParam6REd, pData.dofDOFParam6Slider, pData.dofDOFParam6Lbl));
    return res;
  }

  @Override
  public String getEditingTitle(JWFNumberField sender) {
    return "flame property \"" + sender.getLinkedLabelControl().getText() + "\"";
  }

  @Override
  public MotionCurve getCurveToEdit(String pPropName) {
    if ("altitude".equals(pPropName)) {
      return getSolidRenderingSelectedLight().getAltitudeCurve();
    }
    else if ("azimuth".equals(pPropName)) {
      return getSolidRenderingSelectedLight().getAzimuthCurve();
    }
    return AnimationService.getPropertyCurve(owner.getCurrFlame(), pPropName);
  }

  @Override
  public double getInitialValue(String pPropName) {
    return AnimationService.getPropertyValue(owner.getCurrFlame(), pPropName);
  }

  @Override
  public boolean isEnabled() {
    return owner.getCurrFlame() != null;
  }

  public List<JWFNumberField> getMotionControls() {
    List<JWFNumberField> res = new ArrayList<JWFNumberField>();
    res.add(data.cameraRollREd);
    res.add(data.cameraPitchREd);
    res.add(data.cameraYawREd);
    res.add(data.cameraBankREd);
    res.add(data.cameraPerspectiveREd);
    res.add(data.cameraCentreXREd);
    res.add(data.cameraCentreYREd);
    res.add(data.cameraZoomREd);
    res.add(data.pixelsPerUnitREd);
    res.add(data.camPosXREd);
    res.add(data.camPosYREd);
    res.add(data.camPosZREd);

    res.add(data.brightnessREd);
    res.add(data.contrastREd);
    res.add(data.whiteLevelREd);
    res.add(data.vibrancyREd);
    res.add(data.saturationREd);
    res.add(data.gammaREd);
    res.add(data.gammaThresholdREd);
    res.add(data.lowDensityBrightnessREd);
    res.add(data.balanceRedREd);
    res.add(data.balanceGreenREd);
    res.add(data.balanceBlueREd);
    res.add(data.foregroundOpacityField);

    res.add(data.cameraDOFREd);
    res.add(data.cameraDOFAreaREd);
    res.add(data.cameraDOFExponentREd);
    res.add(data.camZREd);
    res.add(data.dimishZREd);
    res.add(data.focusXREd);
    res.add(data.focusYREd);
    res.add(data.focusZREd);
    res.add(data.dimZDistanceREd);

    res.add(data.dofDOFScaleREd);
    res.add(data.dofDOFAngleREd);
    res.add(data.dofDOFFadeREd);
    res.add(data.dofDOFParam1REd);
    res.add(data.dofDOFParam2REd);
    res.add(data.dofDOFParam3REd);
    res.add(data.dofDOFParam4REd);
    res.add(data.dofDOFParam5REd);
    res.add(data.dofDOFParam6REd);

    res.add(data.tinaSolidRenderingLightAltitudeREd);
    res.add(data.tinaSolidRenderingLightAzimuthREd);

    res.add(data.postSymmetryOrderREd);
    res.add(data.postSymmetryDistanceREd);
    res.add(data.postSymmetryRotationREd);
    res.add(data.postSymmetryCentreXREd);
    res.add(data.postSymmetryCentreYREd);
    res.add(data.postSymmetryAspectREd);
    res.add(data.postSymmetryPanREd);
    res.add(data.postSymmetryPanAngleREd);
    res.add(data.postSymmetryTiltREd);
    res.add(data.postSymmetryCRatioREd);
    res.add(data.postSymmetryLayersREd);
    res.add(data.postSymmetryPhasonREd);
    res.add(data.postSymmetryPhasonAngleREd);
    res.add(data.postSymmetryCutAngleREd);
    res.add(data.postSymmetryCutOffsetREd);
    res.add(data.postSymmetryGapREd);
    res.add(data.postSymmetryAngleREd);
    res.add(data.trailSamplesREd);
    res.add(data.trailMaxLengthREd);
    res.add(data.trailTailREd);
    res.add(data.trailFadeREd);
    res.add(data.trailParam1REd);
    res.add(data.reliefDepthREd);
    res.add(data.reliefSoftnessREd);
    res.add(data.reliefAmbientREd);
    res.add(data.reliefAzimuthREd);
    res.add(data.reliefElevationREd);
    res.add(data.reliefSpecularREd);
    res.add(data.reliefShininessREd);
    res.add(data.reliefTintREd);
    res.add(data.contourLevelsREd);
    res.add(data.contourSoftnessREd);
    res.add(data.contourThresholdREd);
    res.add(data.contourLineWidthREd);
    res.add(data.conformalCentreXREd);
    res.add(data.conformalCentreYREd);
    res.add(data.conformalScaleREd);
    res.add(data.conformalRotationREd);
    res.add(data.conformalTwistREd);
    res.add(data.conformalRatioREd);
    res.add(data.conformalInnerRadiusREd);
    res.add(data.conformalZoomREd);
    res.add(data.conformalPoleXREd);
    res.add(data.conformalPoleYREd);
    res.add(data.trailParam2REd);
    return res;
  }

  public void enableControls() {
    enableControl(data.cameraRollREd, false);
    enableControl(data.cameraPitchREd, false);
    enableControl(data.cameraYawREd, false);
    enableControl(data.cameraBankREd, false);
    enableControl(data.cameraPerspectiveREd, false);
    enableControl(data.cameraCentreXREd, false);
    enableControl(data.cameraCentreYREd, false);
    enableControl(data.cameraZoomREd, false);
    enableControl(data.pixelsPerUnitREd, false);
    enableControl(data.camPosXREd, false);
    enableControl(data.camPosYREd, false);
    enableControl(data.camPosZREd, false);

    enableControl(data.bgTransparencyCBx, false);
    enableControl(data.backgroundColorTypeCmb, false);
    enableControl(data.foregroundOpacityField, false);

    enableControl(data.motionBlurLengthField, false);
    enableControl(data.motionBlurTimeStepField, false);
    enableControl(data.motionBlurDecayField, false);
    enableControl(data.flameFPSField, false);

    enableControl(data.brightnessREd, false);
    enableControl(data.contrastREd, false);
    enableControl(data.whiteLevelREd, false);
    enableControl(data.vibrancyREd, false);
    enableControl(data.saturationREd, false);
    enableControl(data.gammaREd, false);
    enableControl(data.gammaThresholdREd, false);
    enableControl(data.lowDensityBrightnessREd, false);
    enableControl(data.balanceRedREd, false);
    enableControl(data.balanceGreenREd, false);
    enableControl(data.balanceBlueREd, false);

    enableControl(data.dofDOFShapeCmb, false);
    setupDOFParamsControls((DOFBlurShapeType) data.dofDOFShapeCmb.getSelectedItem());
    enableControl(data.dofDOFScaleREd, false);
    enableControl(data.dofDOFAngleREd, false);
    enableControl(data.dofDOFFadeREd, false);
    enableControl(data.dofDOFParam1REd, false);
    enableControl(data.dofDOFParam2REd, false);
    enableControl(data.dofDOFParam3REd, false);
    enableControl(data.dofDOFParam4REd, false);
    enableControl(data.dofDOFParam5REd, false);
    enableControl(data.dofDOFParam6REd, false);

    enableStereo3dUI();
    enableFilterUI();
    enableContourUI();
    enableConformalUI();
    enableReliefUI();
    enableTrailUI();
    enablePostSymmetryUI();
    enableDOFUI();

    enableSolidRenderUI();
  }

  private void enableSolidRenderUI() {
    boolean disabled = getCurrFlame() == null || !getCurrFlame().getSolidRenderSettings().isSolidRenderingEnabled();
    boolean hasLights = getCurrFlame() != null && getCurrFlame().getSolidRenderSettings().getLights().size() > 0;
    boolean hasMaterials = getCurrFlame() != null && getCurrFlame().getSolidRenderSettings().getMaterials().size() > 0;
    boolean aoEnabled = !disabled && getCurrFlame().getSolidRenderSettings().isAoEnabled();
    boolean shadowEnabled = !disabled && ShadowType.areShadowsEnabled(getCurrFlame().getSolidRenderSettings().getShadowType());
    enableControl(data.tinaSolidRenderingAOIntensityREd, disabled || !aoEnabled);
    enableControl(data.tinaSolidRenderingAOSearchRadiusREd, disabled || !aoEnabled);
    enableControl(data.tinaSolidRenderingAOBlurRadiusREd, disabled || !aoEnabled);
    enableControl(data.tinaSolidRenderingAOFalloffREd, disabled || !aoEnabled);
    enableControl(data.tinaSolidRenderingAORadiusSamplesREd, disabled || !aoEnabled);
    enableControl(data.tinaSolidRenderingAOAzimuthSamplesREd, disabled || !aoEnabled);
    enableControl(data.tinaSolidRenderingAOAffectDiffuseREd, disabled || !aoEnabled);
    enableControl(data.tinaSolidRenderingShadowTypeCmb, disabled);
    enableControl(data.tinaSolidRenderingShadowmapSizeCmb, disabled || !shadowEnabled);
    enableControl(data.tinaSolidRenderingShadowSmoothRadiusREd, disabled || !shadowEnabled || !ShadowType.SMOOTH.equals(getCurrFlame().getSolidRenderSettings().getShadowType()));
    enableControl(data.tinaSolidRenderingShadowmapBiasREd, disabled || !shadowEnabled);
    enableControl(data.tinaSolidRenderingEnableAOCBx, disabled);
    enableControl(data.resetSolidRenderingAmbientShadowOptionsBtn, disabled);
    enableControl(data.resetSolidRenderingHardShadowOptionsBtn, disabled);
    enableControl(data.resetSolidRenderingMaterialsBtn, disabled);
    enableControl(data.resetSolidRenderingLightsBtn, disabled);
    enableControl(data.tinaSolidRenderingSelectedLightCmb, disabled || !hasLights);
    enableControl(data.tinaSolidRenderingAddLightBtn, disabled);
    enableControl(data.tinaSolidRenderingDeleteLightBtn, disabled || !hasLights);
    enableControl(data.tinaSolidRenderingLightAltitudeREd, disabled || !hasLights);
    enableControl(data.tinaSolidRenderingLightAzimuthREd, disabled || !hasLights);
    enableControl(data.tinaSolidRenderingLightColorBtn, disabled || !hasLights);
    enableControl(data.tinaSolidRenderingLightCastShadowsCBx, disabled || !hasLights);
    enableControl(data.tinaSolidRenderingLightIntensityREd, disabled || !hasLights);
    enableControl(data.tinaSolidRenderingShadowIntensityREd, disabled || !hasLights);
    enableControl(data.tinaSolidRenderingSelectedMaterialCmb, disabled || !hasMaterials);
    enableControl(data.tinaSolidRenderingAddMaterialBtn, disabled);
    enableControl(data.tinaSolidRenderingDeleteMaterialBtn, disabled || !hasMaterials);
    enableControl(data.tinaSolidRenderingMaterialDiffuseREd, disabled || !hasMaterials);
    enableControl(data.tinaSolidRenderingMaterialAmbientREd, disabled || !hasMaterials);
    enableControl(data.tinaSolidRenderingMaterialSpecularREd, disabled || !hasMaterials);
    enableControl(data.tinaSolidRenderingMaterialSpecularSharpnessREd, disabled || !hasMaterials);
    enableControl(data.tinaSolidRenderingMaterialSpecularColorBtn, disabled || !hasMaterials);
    enableControl(data.tinaSolidRenderingMaterialDiffuseResponseCmb, disabled || !hasMaterials);
    enableControl(data.tinaSolidRenderingMaterialReflectionMapIntensityREd, disabled || !hasMaterials);
    enableControl(data.tinaSolidRenderingMaterialReflMapBtn, disabled || !hasMaterials);
    enableControl(data.tinaSolidRenderingMaterialReflectionMappingCmb, disabled || !hasMaterials);
    enableControl(data.tinaSolidRenderingMaterialSelectReflMapBtn, disabled || !hasMaterials);
    enableControl(data.tinaSolidRenderingMaterialRemoveReflMapBtn, disabled || !hasMaterials);

    enableBokehPanels();
    enableControl(data.resetPostBokehSettingsBtn, disabled);
    enableControl(data.postBokehIntensityREd, disabled);
    enableControl(data.postBokehBrightnessREd, disabled);
    enableControl(data.postBokehSizeREd, disabled);
    enableControl(data.postBokehActivationREd, disabled);
    enableControl(data.postBokehFilterKernelCmb, disabled);
  }

  private void enableStereo3dUI() {
    Stereo3dMode stereo3dMode = (Stereo3dMode) data.stereo3dModeCmb.getSelectedItem();
    enableControl(data.stereo3dModeCmb, false);
    enableControl(data.stereo3dAngleREd, Stereo3dMode.NONE.equals(stereo3dMode));
    enableControl(data.stereo3dEyeDistREd, Stereo3dMode.NONE.equals(stereo3dMode));
    enableControl(data.stereo3dFocalOffsetREd, Stereo3dMode.NONE.equals(stereo3dMode));
    enableControl(data.stereo3dLeftEyeColorCmb, !Stereo3dMode.ANAGLYPH.equals(stereo3dMode));
    enableControl(data.stereo3dRightEyeColorCmb, !Stereo3dMode.ANAGLYPH.equals(stereo3dMode));
    enableControl(data.stereo3dInterpolatedImageCountREd, !Stereo3dMode.INTERPOLATED_IMAGES.equals(stereo3dMode));
    enableControl(data.stereo3dPreviewCmb, Stereo3dMode.NONE.equals(stereo3dMode));
    enableControl(data.stereo3dSwapSidesCBx, Stereo3dMode.NONE.equals(stereo3dMode));
  }

  private Flame getCurrFlame() {
    return owner.getCurrFlame();
  }

  private boolean isNoRefresh() {
    return owner.isNoRefresh();
  }

  private void setNoRefresh(boolean pNoRefresh) {
    owner.setNoRefresh(pNoRefresh);
  }

  private void flameSliderChanged(JSlider pSlider, JWFNumberField pTextField, String pProperty, double pSliderScale, boolean pAllowUseCache) {
    if (isNoRefresh() || getCurrFlame() == null)
      return;
    setNoRefresh(true);
    try {
      owner.getFrameControlsUtil().valueChangedBySlider(getCurrFlame(), pSlider, pTextField, pProperty, pSliderScale);
      owner.refreshFlameImage(true, false, 1, true, pAllowUseCache);
    }
    finally {
      setNoRefresh(false);
    }
  }

  private void flameSliderChanged(JSlider pSlider, JWFNumberField pTextField, String pProperty, double pSliderScale, boolean pAllowUseCache, boolean pMouseDown) {
    if (isNoRefresh() || getCurrFlame() == null)
      return;
    setNoRefresh(true);
    try {
      owner.getFrameControlsUtil().valueChangedBySlider(getCurrFlame(), pSlider, pTextField, pProperty, pSliderScale);
      owner.refreshFlameImage(true, pMouseDown, 1, true, pAllowUseCache);
    }
    finally {
      setNoRefresh(false);
    }
  }

  public void cameraYawSlider_stateChanged(ChangeEvent e, boolean pMouseDown) {
    flameSliderChanged(data.cameraYawSlider, data.cameraYawREd, "camYaw", 1.0, false, pMouseDown);
  }

  public void cameraPerspectiveSlider_stateChanged(ChangeEvent e, boolean pMouseDown) {
    flameSliderChanged(data.cameraPerspectiveSlider, data.cameraPerspectiveREd, "camPerspective", TinaController.SLIDER_SCALE_PERSPECTIVE, false, pMouseDown);
  }

  public void cameraPitchSlider_stateChanged(ChangeEvent e, boolean pMouseDown) {
    flameSliderChanged(data.cameraPitchSlider, data.cameraPitchREd, "camPitch", 1.0, false, pMouseDown);
  }

  public void xFormAntialiasAmountSlider_changed() {
    flameSliderChanged(data.xFormAntialiasAmountSlider, data.xFormAntialiasAmountREd, "antialiasAmount", TinaController.SLIDER_SCALE_COLOR, false);
  }

  public void deRadiusSlider_changed() {
    flameSliderChanged(data.deRadiusSlider, data.deRadiusREd, "deRadius", TinaController.SLIDER_SCALE_COLOR, false);
  }

  public void deCurveSlider_changed() {
    flameSliderChanged(data.deCurveSlider, data.deCurveREd, "deCurve", TinaController.SLIDER_SCALE_COLOR, false);
  }

  public void deComparisonLineSlider_changed() {
    flameSliderChanged(data.deComparisonLineSlider, data.deComparisonLineREd, "deComparisonLine", TinaController.SLIDER_SCALE_COLOR, false);
  }

  public void xFormAntialiasRadiusSlider_changed() {
    flameSliderChanged(data.xFormAntialiasRadiusSlider, data.xFormAntialiasRadiusREd, "antialiasRadius", TinaController.SLIDER_SCALE_COLOR, false);
  }

  public void xFormAntialiasAmountREd_changed() {
    flameTextFieldChanged(data.xFormAntialiasAmountSlider, data.xFormAntialiasAmountREd, "antialiasAmount", TinaController.SLIDER_SCALE_COLOR, false);
  }

  public void xFormAntialiasRadiusREd_changed() {
    flameTextFieldChanged(data.xFormAntialiasRadiusSlider, data.xFormAntialiasRadiusREd, "antialiasRadius", TinaController.SLIDER_SCALE_COLOR, false);
  }

  public void deRadiusREd_changed() {
    flameTextFieldChanged(data.deRadiusSlider, data.deRadiusREd, "deRadius", TinaController.SLIDER_SCALE_COLOR, false);
  }

  public void deCurveREd_changed() {
    flameTextFieldChanged(data.deCurveSlider, data.deCurveREd, "deCurve", TinaController.SLIDER_SCALE_COLOR, false);
  }

  public void deComparisonLineREd_changed() {
    flameTextFieldChanged(data.deComparisonLineSlider, data.deComparisonLineREd, "deComparisonLine", TinaController.SLIDER_SCALE_COLOR, false);
  }

  public void focusZSlider_stateChanged(ChangeEvent e) {
    flameSliderChanged(data.focusZSlider, data.focusZREd, "focusZ", TinaController.SLIDER_SCALE_ZPOS, false);
  }

  public void focusXSlider_stateChanged(ChangeEvent e) {
    flameSliderChanged(data.focusXSlider, data.focusXREd, "focusX", TinaController.SLIDER_SCALE_ZPOS, false);
  }

  public void focusYSlider_stateChanged(ChangeEvent e) {
    flameSliderChanged(data.focusYSlider, data.focusYREd, "focusY", TinaController.SLIDER_SCALE_ZPOS, false);
  }

  public void diminishZSlider_stateChanged(ChangeEvent e) {
    flameSliderChanged(data.dimishZSlider, data.dimishZREd, "dimishZ", TinaController.SLIDER_SCALE_ZPOS, false);
  }

  public void dimZDistanceSlider_stateChanged(ChangeEvent e) {
    flameSliderChanged(data.dimZDistanceSlider, data.dimZDistanceREd, "dimZDistance", TinaController.SLIDER_SCALE_ZPOS, false);
  }

  public void camZSlider_stateChanged(ChangeEvent e) {
    flameSliderChanged(data.camZSlider, data.camZREd, "camZ", TinaController.SLIDER_SCALE_ZPOS, false);
  }

  public void cameraDOFSlider_stateChanged(ChangeEvent e) {
    flameSliderChanged(data.cameraDOFSlider, data.cameraDOFREd, "camDOF", TinaController.SLIDER_SCALE_DOF, false);
  }

  public void cameraDOFAreaSlider_stateChanged(ChangeEvent e) {
    flameSliderChanged(data.cameraDOFAreaSlider, data.cameraDOFAreaREd, "camDOFArea", TinaController.SLIDER_SCALE_DOF_AREA, false);
  }

  public void cameraDOFExponentSlider_stateChanged(ChangeEvent e) {
    flameSliderChanged(data.cameraDOFExponentSlider, data.cameraDOFExponentREd, "camDOFExponent", TinaController.SLIDER_SCALE_DOF_EXPONENT, false);
  }

  public void cameraRollSlider_stateChanged(ChangeEvent e, boolean pMouseDown) {
    flameSliderChanged(data.cameraRollSlider, data.cameraRollREd, "camRoll", 1.0, false, pMouseDown);
  }

  public void cameraBankSlider_stateChanged(ChangeEvent e, boolean pMouseDown) {
    flameSliderChanged(data.cameraBankSlider, data.cameraBankREd, "camBank", 1.0, false, pMouseDown);
  }

  public void cameraCentreYSlider_stateChanged(ChangeEvent e, boolean pMouseDown) {
    flameSliderChanged(data.cameraCentreYSlider, data.cameraCentreYREd, "centreY", TinaController.SLIDER_SCALE_CENTRE, false, pMouseDown);
  }

  public void cameraCentreXSlider_stateChanged(ChangeEvent e, boolean pMouseDown) {
    flameSliderChanged(data.cameraCentreXSlider, data.cameraCentreXREd, "centreX", TinaController.SLIDER_SCALE_CENTRE, false, pMouseDown);
  }

  public void cameraZoomSlider_stateChanged(ChangeEvent e, boolean pMouseDown) {
    flameSliderChanged(data.cameraZoomSlider, data.cameraZoomREd, "camZoom", TinaController.SLIDER_SCALE_ZOOM, false, pMouseDown);
  }

  public void brightnessSlider_stateChanged(ChangeEvent e, boolean pMouseDown) {
    flameSliderChanged(data.brightnessSlider, data.brightnessREd, "brightness", TinaController.SLIDER_SCALE_BRIGHTNESS_CONTRAST_VIBRANCY, true, pMouseDown);
  }

  public void vibrancySlider_stateChanged(ChangeEvent e, boolean pMouseDown) {
    flameSliderChanged(data.vibrancySlider, data.vibrancyREd, "vibrancy", TinaController.SLIDER_SCALE_BRIGHTNESS_CONTRAST_VIBRANCY, true, pMouseDown);
  }

  public void lowDensityBrightnessSlider_stateChanged(ChangeEvent e, boolean pMouseDown) {
    flameSliderChanged(data.lowDensityBrightnessSlider, data.lowDensityBrightnessREd, "lowDensityBrightness", TinaController.SLIDER_SCALE_BRIGHTNESS_CONTRAST_VIBRANCY, true, pMouseDown);
  }

  public void balanceRedSlider_stateChanged(ChangeEvent e, boolean pMouseDown) {
    flameSliderChanged(data.balanceRedSlider, data.balanceRedREd, "balanceRed", TinaController.SLIDER_SCALE_BRIGHTNESS_CONTRAST_VIBRANCY, true, pMouseDown);
  }

  public void balanceGreenSlider_stateChanged(ChangeEvent e, boolean pMouseDown) {
    flameSliderChanged(data.balanceGreenSlider, data.balanceGreenREd, "balanceGreen", TinaController.SLIDER_SCALE_BRIGHTNESS_CONTRAST_VIBRANCY, true, pMouseDown);
  }

  public void balanceBlueSlider_stateChanged(ChangeEvent e, boolean pMouseDown) {
    flameSliderChanged(data.balanceBlueSlider, data.balanceBlueREd, "balanceBlue", TinaController.SLIDER_SCALE_BRIGHTNESS_CONTRAST_VIBRANCY, true, pMouseDown);
  }

  public void saturationSlider_stateChanged(ChangeEvent e, boolean pMouseDown) {
    flameSliderChanged(data.saturationSlider, data.saturationREd, "saturation", TinaController.SLIDER_SCALE_BRIGHTNESS_CONTRAST_VIBRANCY, true, pMouseDown);
  }

  public void filterRadiusSlider_stateChanged(ChangeEvent e) {
    flameSliderChanged(data.filterRadiusSlider, data.filterRadiusREd, "spatialFilterRadius", TinaController.SLIDER_SCALE_FILTER_RADIUS, false);
    owner.refreshFilterKernelPreviewImg();
  }

  public void filterSharpnessSlider_stateChanged(ChangeEvent e) {
    flameSliderChanged(data.tinaFilterSharpnessSlider, data.tinaFilterSharpnessREd, "spatialFilterSharpness", TinaController.SLIDER_SCALE_FILTER_RADIUS, false);
  }

  public void filterLowDensitySlider_stateChanged(ChangeEvent e) {
    flameSliderChanged(data.tinaFilterLowDensitySlider, data.tinaFilterLowDensityREd, "spatialFilterLowDensity", TinaController.SLIDER_SCALE_FILTER_RADIUS, false);
  }

  public void gammaThresholdSlider_stateChanged(ChangeEvent e, boolean pMouseDown) {
    flameSliderChanged(data.gammaThresholdSlider, data.gammaThresholdREd, "gammaThreshold", TinaController.SLIDER_SCALE_GAMMA_THRESHOLD, true, pMouseDown);
  }

  public void vibrancyREd_changed(boolean pMouseDown) {
    flameTextFieldChanged(data.vibrancySlider, data.vibrancyREd, "vibrancy", TinaController.SLIDER_SCALE_BRIGHTNESS_CONTRAST_VIBRANCY, true, pMouseDown);
  }

  public void lowDensityBrightnessREd_changed(boolean pMouseDown) {
    flameTextFieldChanged(data.lowDensityBrightnessSlider, data.lowDensityBrightnessREd, "lowDensityBrightness", TinaController.SLIDER_SCALE_BRIGHTNESS_CONTRAST_VIBRANCY, true, pMouseDown);
  }

  public void balanceRedREd_changed(boolean pMouseDown) {
    flameTextFieldChanged(data.balanceRedSlider, data.balanceRedREd, "balanceRed", TinaController.SLIDER_SCALE_BRIGHTNESS_CONTRAST_VIBRANCY, true);
  }

  public void balanceGreenREd_changed(boolean pMouseDown) {
    flameTextFieldChanged(data.balanceGreenSlider, data.balanceGreenREd, "balanceGreen", TinaController.SLIDER_SCALE_BRIGHTNESS_CONTRAST_VIBRANCY, true, pMouseDown);
  }

  public void balanceBlueREd_changed(boolean pMouseDown) {
    flameTextFieldChanged(data.balanceBlueSlider, data.balanceBlueREd, "balanceBlue", TinaController.SLIDER_SCALE_BRIGHTNESS_CONTRAST_VIBRANCY, true, pMouseDown);
  }

  public void saturationREd_changed(boolean pMouseDown) {
    flameTextFieldChanged(data.saturationSlider, data.saturationREd, "saturation", TinaController.SLIDER_SCALE_BRIGHTNESS_CONTRAST_VIBRANCY, true, pMouseDown);
  }

  public void pixelsPerUnitSlider_stateChanged(ChangeEvent e, boolean pMouseDown) {
    flameSliderChanged(data.pixelsPerUnitSlider, data.pixelsPerUnitREd, "pixelsPerUnit", 1.0, false, pMouseDown);
  }

  private void flameTextFieldChanged(JSlider pSlider, JWFNumberField pTextField, String pProperty, double pSliderScale, boolean pAllowUseCache) {
    if (isNoRefresh()) {
      return;
    }
    if (getCurrFlame() == null) {
      return;
    }
    setNoRefresh(true);
    try {
      owner.getFrameControlsUtil().valueChangedByTextField(getCurrFlame(), pSlider, pTextField, pProperty, pSliderScale, 0.0);
      owner.refreshFlameImage(true, false, 1, true, pAllowUseCache);
    }
    finally {
      setNoRefresh(false);
    }
  }

  private void flameTextFieldChanged(JSlider pSlider, JWFNumberField pTextField, String pProperty, double pSliderScale, boolean pAllowUseCache, boolean pMouseDown) {
    if (isNoRefresh()) {
      return;
    }
    if (getCurrFlame() == null) {
      return;
    }
    setNoRefresh(true);
    try {
      owner.getFrameControlsUtil().valueChangedByTextField(getCurrFlame(), pSlider, pTextField, pProperty, pSliderScale, 0.0);
      owner.refreshFlameImage(true, pMouseDown, 1, true, pAllowUseCache);
    }
    finally {
      setNoRefresh(false);
    }
  }

  public void cameraCentreYREd_changed(boolean pMouseDown) {
    flameTextFieldChanged(data.cameraCentreYSlider, data.cameraCentreYREd, "centreY", TinaController.SLIDER_SCALE_CENTRE, false, pMouseDown);
  }

  public void cameraCentreXREd_changed(boolean pMouseDown) {
    flameTextFieldChanged(data.cameraCentreXSlider, data.cameraCentreXREd, "centreX", TinaController.SLIDER_SCALE_CENTRE, false, pMouseDown);
  }

  public void cameraZoomREd_changed(boolean pMouseDown) {
    flameTextFieldChanged(data.cameraZoomSlider, data.cameraZoomREd, "camZoom", TinaController.SLIDER_SCALE_ZOOM, false, pMouseDown);
  }

  public void filterRadiusREd_changed() {
    flameTextFieldChanged(data.filterRadiusSlider, data.filterRadiusREd, "spatialFilterRadius", TinaController.SLIDER_SCALE_FILTER_RADIUS, false);
    owner.refreshFilterKernelPreviewImg();
  }

  public void filterSharpnessREd_changed() {
    flameTextFieldChanged(data.tinaFilterSharpnessSlider, data.tinaFilterSharpnessREd, "spatialFilterSharpness", TinaController.SLIDER_SCALE_FILTER_RADIUS, false);
  }

  public void filterLowDensityREd_changed() {
    flameTextFieldChanged(data.tinaFilterLowDensitySlider, data.tinaFilterLowDensityREd, "spatialFilterLowDensity", TinaController.SLIDER_SCALE_FILTER_RADIUS, false);
  }

  public void gammaREd_changed(boolean pMouseDown) {
    flameTextFieldChanged(data.gammaSlider, data.gammaREd, "gamma", TinaController.SLIDER_SCALE_GAMMA, true, pMouseDown);
  }

  public void gammaThresholdREd_changed(boolean pMouseDown) {
    flameTextFieldChanged(data.gammaThresholdSlider, data.gammaThresholdREd, "gammaThreshold", TinaController.SLIDER_SCALE_GAMMA_THRESHOLD, true, pMouseDown);
  }

  public void contrastREd_changed(boolean pMouseDown) {
    flameTextFieldChanged(data.contrastSlider, data.contrastREd, "contrast", TinaController.SLIDER_SCALE_BRIGHTNESS_CONTRAST_VIBRANCY, true, pMouseDown);
  }

  public void whiteLevelREd_changed(boolean pMouseDown) {
    flameTextFieldChanged(data.whiteLevelSlider, data.whiteLevelREd, "whiteLevel", 1.0, true, pMouseDown);
  }

  public void gammaSlider_stateChanged(ChangeEvent e, boolean pMouseDown) {
    flameSliderChanged(data.gammaSlider, data.gammaREd, "gamma", TinaController.SLIDER_SCALE_GAMMA, true, pMouseDown);
  }

  public void pixelsPerUnitREd_changed(boolean pMouseDown) {
    flameTextFieldChanged(data.pixelsPerUnitSlider, data.pixelsPerUnitREd, "pixelsPerUnit", 1.0, false, pMouseDown);
  }

  public void brightnessREd_changed(boolean pMouseDown) {
    flameTextFieldChanged(data.brightnessSlider, data.brightnessREd, "brightness", TinaController.SLIDER_SCALE_BRIGHTNESS_CONTRAST_VIBRANCY, true, pMouseDown);
  }

  public void contrastSlider_stateChanged(ChangeEvent e, boolean pMouseDown) {
    flameSliderChanged(data.contrastSlider, data.contrastREd, "contrast", TinaController.SLIDER_SCALE_BRIGHTNESS_CONTRAST_VIBRANCY, true, pMouseDown);
  }

  public void whiteLevelSlider_stateChanged(ChangeEvent e, boolean pMouseDown) {
    flameSliderChanged(data.whiteLevelSlider, data.whiteLevelREd, "whiteLevel", 1.0, true, pMouseDown);
  }

  public void cameraRollREd_changed(boolean pMouseDown) {
    flameTextFieldChanged(data.cameraRollSlider, data.cameraRollREd, "camRoll", 1.0, false, pMouseDown);
  }

  public void cameraPitchREd_changed(boolean pMouseDown) {
    flameTextFieldChanged(data.cameraPitchSlider, data.cameraPitchREd, "camPitch", 1.0, false, pMouseDown);
  }

  public void cameraYawREd_changed(boolean pMouseDown) {
    flameTextFieldChanged(data.cameraYawSlider, data.cameraYawREd, "camYaw", 1.0, false, pMouseDown);
  }

  public void cameraBankREd_changed(boolean pMouseDown) {
    flameTextFieldChanged(data.cameraBankSlider, data.cameraBankREd, "camBank", 1.0, false, pMouseDown);
  }

  public void cameraPerspectiveREd_changed(boolean pMouseDown) {
    flameTextFieldChanged(data.cameraPerspectiveSlider, data.cameraPerspectiveREd, "camPerspective", TinaController.SLIDER_SCALE_PERSPECTIVE, false, pMouseDown);
  }

  public void focusXREd_changed() {
    flameTextFieldChanged(data.focusXSlider, data.focusXREd, "focusX", TinaController.SLIDER_SCALE_ZPOS, false);
  }

  public void focusYREd_changed() {
    flameTextFieldChanged(data.focusYSlider, data.focusYREd, "focusY", TinaController.SLIDER_SCALE_ZPOS, false);
  }

  public void focusZREd_changed() {
    flameTextFieldChanged(data.focusZSlider, data.focusZREd, "focusZ", TinaController.SLIDER_SCALE_ZPOS, false);
  }

  public void diminishZREd_changed() {
    flameTextFieldChanged(data.dimishZSlider, data.dimishZREd, "dimishZ", TinaController.SLIDER_SCALE_ZPOS, false);
  }

  public void dimZDistanceREd_changed() {
    flameTextFieldChanged(data.dimZDistanceSlider, data.dimZDistanceREd, "dimZDistance", TinaController.SLIDER_SCALE_ZPOS, false);
  }

  public void cameraDOFREd_changed() {
    flameTextFieldChanged(data.cameraDOFSlider, data.cameraDOFREd, "camDOF", TinaController.SLIDER_SCALE_DOF, false);
  }

  public void camZREd_changed() {
    flameTextFieldChanged(data.camZSlider, data.camZREd, "camZ", TinaController.SLIDER_SCALE_ZPOS, false);
  }

  public void cameraDOFAreaREd_changed() {
    flameTextFieldChanged(data.cameraDOFAreaSlider, data.cameraDOFAreaREd, "camDOFArea", TinaController.SLIDER_SCALE_DOF_AREA, false);
  }

  public void cameraDOFExponentREd_changed() {
    flameTextFieldChanged(data.cameraDOFExponentSlider, data.cameraDOFExponentREd, "camDOFExponent", TinaController.SLIDER_SCALE_DOF_EXPONENT, false);
  }

  public void enableDOFUI() {
    boolean newDOF = getCurrFlame() != null ? getCurrFlame().isNewCamDOF() : false;
    data.newDOFCBx.setEnabled(getCurrFlame() != null);
    data.mouseTransformEditFocusPointButton.setEnabled(newDOF);
    data.focusXREd.setEnabled(newDOF);
    data.focusXSlider.setEnabled(newDOF);
    data.focusYREd.setEnabled(newDOF);
    data.focusYSlider.setEnabled(newDOF);
    data.focusZREd.setEnabled(newDOF);
    data.focusZSlider.setEnabled(newDOF);
    data.cameraDOFAreaREd.setEnabled(newDOF);
    data.cameraDOFAreaSlider.setEnabled(newDOF);
    data.cameraDOFExponentREd.setEnabled(newDOF);
    data.cameraDOFExponentSlider.setEnabled(newDOF);
    data.camZREd.setEnabled(!newDOF);
    data.camZSlider.setEnabled(!newDOF);
    data.dimishZREd.setEnabled(getCurrFlame() != null);
    data.dimishZSlider.setEnabled(getCurrFlame() != null);
    data.dimishZColorButton.setEnabled(getCurrFlame() != null);
    data.dimZDistanceREd.setEnabled(getCurrFlame() != null);
    data.dimZDistanceSlider.setEnabled(getCurrFlame() != null);
  }

  public void postSymmetryCutAngleREd_changed() {
    flameTextFieldChanged(data.postSymmetryCutAngleSlider, data.postSymmetryCutAngleREd, "postSymmetryCutAngle", 1.0, false);
  }

  public void postSymmetryCutAngleSlider_changed(ChangeEvent e) {
    flameSliderChanged(data.postSymmetryCutAngleSlider, data.postSymmetryCutAngleREd, "postSymmetryCutAngle", 1.0, false);
  }

  public void postSymmetryCutAngleREd_reset() {
    flameTextFieldReset(data.postSymmetryCutAngleSlider, data.postSymmetryCutAngleREd, "postSymmetryCutAngle", 1.0, false);
  }

  public void postSymmetryCutOffsetREd_changed() {
    flameTextFieldChanged(data.postSymmetryCutOffsetSlider, data.postSymmetryCutOffsetREd, "postSymmetryCutOffset", 100.0, false);
  }

  public void postSymmetryCutOffsetSlider_changed(ChangeEvent e) {
    flameSliderChanged(data.postSymmetryCutOffsetSlider, data.postSymmetryCutOffsetREd, "postSymmetryCutOffset", 100.0, false);
  }

  public void postSymmetryCutOffsetREd_reset() {
    flameTextFieldReset(data.postSymmetryCutOffsetSlider, data.postSymmetryCutOffsetREd, "postSymmetryCutOffset", 100.0, false);
  }

  public void postSymmetryGapREd_changed() {
    flameTextFieldChanged(data.postSymmetryGapSlider, data.postSymmetryGapREd, "postSymmetryGap", 1000.0, false);
  }

  public void postSymmetryGapSlider_changed(ChangeEvent e) {
    flameSliderChanged(data.postSymmetryGapSlider, data.postSymmetryGapREd, "postSymmetryGap", 1000.0, false);
  }

  public void postSymmetryGapREd_reset() {
    flameTextFieldReset(data.postSymmetryGapSlider, data.postSymmetryGapREd, "postSymmetryGap", 1000.0, false);
  }

  public void postSymmetryCutCBx_changed() {
    if (!isNoRefresh()) {
      Flame flame = getCurrFlame();
      if (flame != null && flame.isPostSymmetryCut() != data.postSymmetryCutCBx.isSelected()) {
        owner.saveUndoPoint();
        flame.setPostSymmetryCut(data.postSymmetryCutCBx.isSelected());
        enablePostSymmetryUI();
        owner.refreshFlameImage(true, false, 1, true, false);
      }
    }
  }

  public void postSymmetryHyperPREd_changed() {
    flameTextFieldChanged(data.postSymmetryHyperPSlider, data.postSymmetryHyperPREd, "postSymmetryHyperP", 1.0, false);
  }

  public void postSymmetryHyperPSlider_changed(ChangeEvent e) {
    flameSliderChanged(data.postSymmetryHyperPSlider, data.postSymmetryHyperPREd, "postSymmetryHyperP", 1.0, false);
  }

  public void postSymmetryHyperPREd_reset() {
    flameTextFieldReset(data.postSymmetryHyperPSlider, data.postSymmetryHyperPREd, "postSymmetryHyperP", 1.0, false);
  }

  public void postSymmetryHyperQREd_changed() {
    flameTextFieldChanged(data.postSymmetryHyperQSlider, data.postSymmetryHyperQREd, "postSymmetryHyperQ", 1.0, false);
  }

  public void postSymmetryHyperQSlider_changed(ChangeEvent e) {
    flameSliderChanged(data.postSymmetryHyperQSlider, data.postSymmetryHyperQREd, "postSymmetryHyperQ", 1.0, false);
  }

  public void postSymmetryHyperQREd_reset() {
    flameTextFieldReset(data.postSymmetryHyperQSlider, data.postSymmetryHyperQREd, "postSymmetryHyperQ", 1.0, false);
  }

  public void postSymmetryPhasonREd_changed() {
    flameTextFieldChanged(data.postSymmetryPhasonSlider, data.postSymmetryPhasonREd, "postSymmetryPhason", 100.0, false);
  }

  public void postSymmetryPhasonSlider_changed(ChangeEvent e) {
    flameSliderChanged(data.postSymmetryPhasonSlider, data.postSymmetryPhasonREd, "postSymmetryPhason", 100.0, false);
  }

  public void postSymmetryPhasonREd_reset() {
    flameTextFieldReset(data.postSymmetryPhasonSlider, data.postSymmetryPhasonREd, "postSymmetryPhason", 100.0, false);
  }

  public void postSymmetryPhasonAngleREd_changed() {
    flameTextFieldChanged(data.postSymmetryPhasonAngleSlider, data.postSymmetryPhasonAngleREd, "postSymmetryPhasonAngle", 1.0, false);
  }

  public void postSymmetryPhasonAngleSlider_changed(ChangeEvent e) {
    flameSliderChanged(data.postSymmetryPhasonAngleSlider, data.postSymmetryPhasonAngleREd, "postSymmetryPhasonAngle", 1.0, false);
  }

  public void postSymmetryPhasonAngleREd_reset() {
    flameTextFieldReset(data.postSymmetryPhasonAngleSlider, data.postSymmetryPhasonAngleREd, "postSymmetryPhasonAngle", 1.0, false);
  }

  /** shows or hides a row of the post symmetry panel: its field, slider and the label linked to the field */
  private void setPostSymmetryRowVisible(JWFNumberField pField, JSlider pSlider, boolean pVisible) {
    if (pField == null) {
      return;
    }
    pField.setVisible(pVisible);
    if (pSlider != null) {
      pSlider.setVisible(pVisible);
    }
    String lbl = pField.getLinkedLabelControlName();
    if (lbl != null && pField.getParent() != null) {
      for (java.awt.Component c : pField.getParent().getComponents()) {
        if (lbl.equals(c.getName())) {
          c.setVisible(pVisible);
        }
      }
    }
  }

  public void postSymmetryLayersREd_changed() {
    flameTextFieldChanged(data.postSymmetryLayersSlider, data.postSymmetryLayersREd, "postSymmetryLayers", 1.0, false);
  }

  public void postSymmetryLayersSlider_changed(ChangeEvent e) {
    flameSliderChanged(data.postSymmetryLayersSlider, data.postSymmetryLayersREd, "postSymmetryLayers", 1.0, false);
  }

  public void postSymmetryLayersREd_reset() {
    flameTextFieldReset(data.postSymmetryLayersSlider, data.postSymmetryLayersREd, "postSymmetryLayers", 1.0, false);
  }

  public void postSymmetryCRatioREd_changed() {
    flameTextFieldChanged(data.postSymmetryCRatioSlider, data.postSymmetryCRatioREd, "postSymmetryCRatio", TinaController.SLIDER_SCALE_CENTRE, false);
  }

  public void postSymmetryCRatioSlider_changed(ChangeEvent e) {
    flameSliderChanged(data.postSymmetryCRatioSlider, data.postSymmetryCRatioREd, "postSymmetryCRatio", TinaController.SLIDER_SCALE_CENTRE, false);
  }

  public void postSymmetryCRatioREd_reset() {
    flameTextFieldReset(data.postSymmetryCRatioSlider, data.postSymmetryCRatioREd, "postSymmetryCRatio", TinaController.SLIDER_SCALE_CENTRE, false);
  }

  public void postSymmetrySpaceGroupCmb_changed() {
    if (!isNoRefresh()) {
      Flame flame = getCurrFlame();
      int number = data.postSymmetrySpaceGroupCmb.getSelectedIndex() + 1;
      if (flame != null && number >= 1 && number != flame.getPostSymmetrySpaceGroup()) {
        owner.saveUndoPoint();
        flame.setPostSymmetrySpaceGroup(number);
        enablePostSymmetryUI();
        owner.refreshFlameImage(true, false, 1, true, false);
      }
    }
  }

  public void postSymmetryPanREd_changed() {
    flameTextFieldChanged(data.postSymmetryPanSlider, data.postSymmetryPanREd, "postSymmetryPan", 100.0, false);
  }

  public void postSymmetryPanSlider_changed(ChangeEvent e) {
    flameSliderChanged(data.postSymmetryPanSlider, data.postSymmetryPanREd, "postSymmetryPan", 100.0, false);
  }

  public void postSymmetryPanREd_reset() {
    flameTextFieldReset(data.postSymmetryPanSlider, data.postSymmetryPanREd, "postSymmetryPan", 100.0, false);
  }

  public void postSymmetryPanAngleREd_changed() {
    flameTextFieldChanged(data.postSymmetryPanAngleSlider, data.postSymmetryPanAngleREd, "postSymmetryPanAngle", 1.0, false);
  }

  public void postSymmetryPanAngleSlider_changed(ChangeEvent e) {
    flameSliderChanged(data.postSymmetryPanAngleSlider, data.postSymmetryPanAngleREd, "postSymmetryPanAngle", 1.0, false);
  }

  public void postSymmetryPanAngleREd_reset() {
    flameTextFieldReset(data.postSymmetryPanAngleSlider, data.postSymmetryPanAngleREd, "postSymmetryPanAngle", 1.0, false);
  }

  public void postSymmetryTiltREd_changed() {
    flameTextFieldChanged(data.postSymmetryTiltSlider, data.postSymmetryTiltREd, "postSymmetryTilt", 1.0, false);
  }

  public void postSymmetryTiltSlider_changed(ChangeEvent e) {
    flameSliderChanged(data.postSymmetryTiltSlider, data.postSymmetryTiltREd, "postSymmetryTilt", 1.0, false);
  }

  public void postSymmetryTiltREd_reset() {
    flameTextFieldReset(data.postSymmetryTiltSlider, data.postSymmetryTiltREd, "postSymmetryTilt", 1.0, false);
  }

  public void postSymmetryHyperViewCmb_changed() {
    if (!isNoRefresh()) {
      Flame flame = getCurrFlame();
      Object sel = data.postSymmetryHyperViewCmb.getSelectedItem();
      if (flame != null && sel instanceof org.jwildfire.create.tina.base.HyperbolicView && sel != flame.getPostSymmetryHyperView()) {
        owner.saveUndoPoint();
        flame.setPostSymmetryHyperView((org.jwildfire.create.tina.base.HyperbolicView) sel);
        enablePostSymmetryUI();
        owner.refreshFlameImage(true, false, 1, true, false);
      }
    }
  }

  public void enablePostSymmetryUI() {
    boolean enabled = getCurrFlame() != null;
    boolean dihedralEnabled = enabled && PostSymmetryType.DIHEDRAL.equals(getCurrFlame().getPostSymmetryType());
    boolean pointSymmEnabled = enabled && (PostSymmetryType.POINT.equals(getCurrFlame().getPostSymmetryType()) || dihedralEnabled);
    boolean axisSymmEnabled = enabled && (PostSymmetryType.X_AXIS.equals(getCurrFlame().getPostSymmetryType()) || PostSymmetryType.Y_AXIS.equals(getCurrFlame().getPostSymmetryType()));
    PostSymmetryType type = enabled ? getCurrFlame().getPostSymmetryType() : PostSymmetryType.NONE;
    boolean onlyWallpaperEnabled = enabled && type.isWallpaperGroup();
    // wallpaper, frieze and quasiperiodic types share distance, rotation, order (= points plotted per iteration) and centre
    boolean wallpaperEnabled = enabled && type.isTiling();
    enableControl(data.postSymmetryTypeCmb, false);
    // polyhedral groups: no distance (Rotation = spin, Tilt in the place of Lattice angle)
    boolean polyEnabled = enabled && type.isPolyhedral();
    enableControl(data.postSymmetryDistanceREd, (!axisSymmEnabled && !wallpaperEnabled) || polyEnabled);
    // dihedral: rotation = direction of the first mirror
    enableControl(data.postSymmetryRotationREd, !axisSymmEnabled && !wallpaperEnabled && !dihedralEnabled);
    enableControl(data.postSymmetryOrderREd, !pointSymmEnabled && !wallpaperEnabled);
    enableControl(data.postSymmetryCentreXREd, !axisSymmEnabled && !pointSymmEnabled && !wallpaperEnabled);
    enableControl(data.postSymmetryCentreYREd, !axisSymmEnabled && !pointSymmEnabled && !wallpaperEnabled);
    enableControl(data.postSymmetryAspectREd, !(onlyWallpaperEnabled && type.hasFreeAspect()));
    enableControl(data.postSymmetryAngleREd, !(onlyWallpaperEnabled && type.hasFreeAngle()));
    if (data.postSymmetrySpaceGroupCmb != null) {
      // space groups: the group box, Layers and c / a (in the places of p and q); Aspect = b / a and
      // Lattice angle only where the crystal system lets them vary
      boolean space = enabled && type.isSpaceGroup();
      data.postSymmetrySpaceGroupCmb.setVisible(space);
      data.postSymmetrySpaceGroupCmb.setEnabled(space);
      setPostSymmetryRowVisible(data.postSymmetryHyperPREd, data.postSymmetryHyperPSlider, !space);
      setPostSymmetryRowVisible(data.postSymmetryHyperQREd, data.postSymmetryHyperQSlider, !space);
      setPostSymmetryRowVisible(data.postSymmetryLayersREd, data.postSymmetryLayersSlider, space);
      setPostSymmetryRowVisible(data.postSymmetryCRatioREd, data.postSymmetryCRatioSlider, space);
      if (space) {
        org.jwildfire.create.tina.render.SpaceGroupData.CrystalSystem sys = org.jwildfire.create.tina.render.SpaceGroupData
            .getCrystalSystem(org.jwildfire.create.tina.render.SpaceGroupSymmetry.clampGroup(getCurrFlame().getPostSymmetrySpaceGroup()));
        enableControl(data.postSymmetryAspectREd, !sys.hasFreeB());
        enableControl(data.postSymmetryAngleREd, !sys.hasFreeAngle());
        enableControl(data.postSymmetryCRatioREd, !sys.hasFreeC());
        enableControl(data.postSymmetryLayersREd, false);
      }
      else {
        enableControl(data.postSymmetryCRatioREd, true);
        enableControl(data.postSymmetryLayersREd, true);
      }
    }
    if (data.postSymmetryPhasonREd != null) {
      // quasiperiodic tilings show Phason / Phason angle in the place of Aspect / Lattice angle
      boolean quasiType = enabled && type.isQuasiperiodic();
      setPostSymmetryRowVisible(data.postSymmetryAspectREd, data.postSymmetryAspectSlider, !quasiType);
      setPostSymmetryRowVisible(data.postSymmetryAngleREd, data.postSymmetryAngleSlider, !quasiType);
      setPostSymmetryRowVisible(data.postSymmetryPhasonREd, data.postSymmetryPhasonSlider, quasiType);
      setPostSymmetryRowVisible(data.postSymmetryPhasonAngleREd, data.postSymmetryPhasonAngleSlider, quasiType);
      enableControl(data.postSymmetryPhasonREd, !quasiType);
      enableControl(data.postSymmetryPhasonAngleREd, !quasiType);
    }
    if (data.postSymmetryMemberCmb != null) {
      // the group box of the family; for hyperbolic tilings it shares its place with the view box
      PostSymmetryFamily family = PostSymmetryFamily.of(type);
      boolean members = enabled && family.hasMembers();
      data.postSymmetryMemberCmb.setVisible(members);
      data.postSymmetryMemberCmb.setEnabled(members);
      boolean hyperFamily = enabled && type.isHyperbolic();
      data.postSymmetryMemberCmb.setBounds(256, 6, hyperFamily ? 82 : 170, 24);
      if (data.postSymmetryHyperViewCmb != null) {
        data.postSymmetryHyperViewCmb.setBounds(hyperFamily ? 340 : 256, 6, hyperFamily ? 86 : 170, 24);
      }
    }
    if (data.postSymmetryPanREd != null) {
      // hyperbolic: view box (in the place of the space group box), Pan / Pan angle in the place of Aspect /
      // Lattice angle; polyhedral: Tilt in the place of Lattice angle
      boolean hyperType = enabled && type.isHyperbolic();
      boolean quasiType = enabled && type.isQuasiperiodic();
      data.postSymmetryHyperViewCmb.setVisible(hyperType);
      data.postSymmetryHyperViewCmb.setEnabled(hyperType);
      setPostSymmetryRowVisible(data.postSymmetryAspectREd, data.postSymmetryAspectSlider, !quasiType && !hyperType && !polyEnabled);
      setPostSymmetryRowVisible(data.postSymmetryAngleREd, data.postSymmetryAngleSlider, !quasiType && !hyperType && !polyEnabled);
      setPostSymmetryRowVisible(data.postSymmetryPanREd, data.postSymmetryPanSlider, hyperType);
      setPostSymmetryRowVisible(data.postSymmetryPanAngleREd, data.postSymmetryPanAngleSlider, hyperType);
      setPostSymmetryRowVisible(data.postSymmetryTiltREd, data.postSymmetryTiltSlider, polyEnabled);
      enableControl(data.postSymmetryPanREd, !hyperType);
      enableControl(data.postSymmetryPanAngleREd, !hyperType);
      enableControl(data.postSymmetryTiltREd, !polyEnabled);
    }
    if (data.postSymmetryHyperPREd != null) {
      boolean hyper = enabled && type.isHyperbolic();
      enableControl(data.postSymmetryHyperPREd, !hyper);
      enableControl(data.postSymmetryHyperQREd, !hyper);
    }
    if (data.postSymmetryCutCBx != null) {
      boolean cutPossible = wallpaperEnabled || axisSymmEnabled || pointSymmEnabled;
      boolean cutOn = cutPossible && getCurrFlame().isPostSymmetryCut();
      data.postSymmetryCutCBx.setEnabled(cutPossible);
      // quasiperiodic: each copy is cut to its own tile, the cut angle and offset are not used
      boolean quasi = enabled && type.isQuasiperiodic();
      // hyperbolic: Cut angle turns the wedge (rotations only), no offset; with mirrors the wedge is fixed
      boolean hyperbolic = enabled && type.isHyperbolic();
      enableControl(data.postSymmetryCutAngleREd, !(cutOn && !quasi && type != PostSymmetryType.HYPERBOLIC_M));
      enableControl(data.postSymmetryCutOffsetREd, !(cutOn && wallpaperEnabled && !quasi && !hyperbolic && !polyEnabled));
      enableControl(data.postSymmetryGapREd, !cutOn);
    }
  }

  public void enableBGColorUI() {
    boolean enabled = getCurrFlame() != null && (BGColorType.GRADIENT_2X2.equals(getCurrFlame().getBgColorType()) || BGColorType.GRADIENT_2X2_C.equals(getCurrFlame().getBgColorType()));
    data.backgroundColorIndicatorBtn.setEnabled(enabled);
    data.backgroundColorURIndicatorBtn.setEnabled(enabled);
    data.backgroundColorLLIndicatorBtn.setEnabled(enabled);
    data.backgroundColorLRIndicatorBtn.setEnabled(enabled);
    data.backgroundColorCCIndicatorBtn.setEnabled(getCurrFlame() != null && (BGColorType.SINGLE_COLOR.equals(getCurrFlame().getBgColorType()) || BGColorType.GRADIENT_2X2_C.equals(getCurrFlame().getBgColorType())));
  }

  public void enableFilterUI() {
    enableControl(data.tinaFilterTypeCmb, false);
    boolean filterDisabled = data.tinaFilterTypeCmb.getSelectedItem() == null;
    enableControl(data.filterKernelCmb, filterDisabled);
    enableControl(data.filterRadiusREd, filterDisabled);
    boolean adapativeOptionsDisabled = !FilteringType.ADAPTIVE.equals(data.tinaFilterTypeCmb.getSelectedItem());
    enableControl(data.tinaFilterIndicatorCBx, adapativeOptionsDisabled);
    enableControl(data.tinaFilterLowDensityREd, adapativeOptionsDisabled);
    enableControl(data.tinaFilterIndicatorCBx, adapativeOptionsDisabled);

    enableControl(data.tinaSpatialOversamplingREd, false);
    enableControl(data.tinaAIPostDenoiserCmb, false);
    enableControl(data.tinaAIDenoiserOnlyForCPUCBx, false);

    {
      AIPostDenoiserType denoiserType = (AIPostDenoiserType) data.tinaAIPostDenoiserCmb.getSelectedItem();
      if (denoiserType == null) {
        denoiserType = AIPostDenoiserType.NONE;
      }
      switch (denoiserType) {
        case OPTIX:
          data.tinaOptixDenoiseButton.setIcon(new ImageIcon(MainEditorFrame.class.getResource("/org/jwildfire/swing/icons/new/nvidia.png")));
          data.tinaOptixDenoiseButton.setToolTipText("OptiX denoiser applied to the current preview. To achieve better results, perform a full preview render before.");
          data.tinaOptixDenoiseButton.setVisible(true);
          data.tinaAIPostDenoiseExternalImageBtn.setVisible(true);
          enableControl(data.tinaOptiXDenoiserBlendField, false);
          break;
        case OIDN:
          data.tinaOptixDenoiseButton.setIcon(new ImageIcon(MainEditorFrame.class.getResource("/org/jwildfire/swing/icons/new/OIDN.png")));
          data.tinaOptixDenoiseButton.setToolTipText("OIDN denoiser applied to the current preview. To achieve better results, perform a full preview render before.");
          data.tinaOptixDenoiseButton.setVisible(true);
          data.tinaAIPostDenoiseExternalImageBtn.setVisible(true);
          enableControl(data.tinaOptiXDenoiserBlendField, true);
          break;
        case NONE:
        default:
          enableControl(data.tinaOptiXDenoiserBlendField, true);
          data.tinaOptixDenoiseButton.setVisible(false);
          data.tinaAIPostDenoiseExternalImageBtn.setVisible(false);
          break;
      }
    }
  }

  public void refreshFlameValues() {
    boolean oldNoRefrsh = isNoRefresh();
    setNoRefresh(true);
    try {
      refreshReflMapColorIndicator();

      refreshSolidRenderingSelectedLightCmb();
      refreshSolidRenderingSelectedMaterialCmb();

      owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.camPosXSlider, data.camPosXREd, "camPosX", TinaController.SLIDER_SCALE_CENTRE);
      owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.camPosYSlider, data.camPosYREd, "camPosY", TinaController.SLIDER_SCALE_CENTRE);
      owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.camPosZSlider, data.camPosZREd, "camPosZ", TinaController.SLIDER_SCALE_CENTRE);
      owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.cameraPerspectiveSlider, data.cameraPerspectiveREd, "camPerspective", TinaController.SLIDER_SCALE_PERSPECTIVE);
      owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.cameraZoomSlider, data.cameraZoomREd, "camZoom", TinaController.SLIDER_SCALE_ZOOM);
      owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.cameraDOFSlider, data.cameraDOFREd, "camDOF", TinaController.SLIDER_SCALE_DOF);
      owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.cameraDOFAreaSlider, data.cameraDOFAreaREd, "camDOFArea", TinaController.SLIDER_SCALE_DOF_AREA);
      owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.cameraDOFExponentSlider, data.cameraDOFExponentREd, "camDOFExponent", TinaController.SLIDER_SCALE_DOF_EXPONENT);
      owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.camZSlider, data.camZREd, "camZ", TinaController.SLIDER_SCALE_ZPOS);
      data.newDOFCBx.setSelected(getCurrFlame().isNewCamDOF());
      owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.brightnessSlider, data.brightnessREd, "brightness", TinaController.SLIDER_SCALE_BRIGHTNESS_CONTRAST_VIBRANCY);
      owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.saturationSlider, data.saturationREd, "saturation", TinaController.SLIDER_SCALE_BRIGHTNESS_CONTRAST_VIBRANCY);
      owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.contrastSlider, data.contrastREd, "contrast", TinaController.SLIDER_SCALE_BRIGHTNESS_CONTRAST_VIBRANCY);
      owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.whiteLevelSlider, data.whiteLevelREd, "whiteLevel", 1.0);
      owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.vibrancySlider, data.vibrancyREd, "vibrancy", TinaController.SLIDER_SCALE_BRIGHTNESS_CONTRAST_VIBRANCY);
      owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.gammaSlider, data.gammaREd, "gamma", TinaController.SLIDER_SCALE_GAMMA);
      owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.filterRadiusSlider, data.filterRadiusREd, "spatialFilterRadius", TinaController.SLIDER_SCALE_FILTER_RADIUS);
      owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.tinaFilterSharpnessSlider, data.tinaFilterSharpnessREd, "spatialFilterSharpness", TinaController.SLIDER_SCALE_FILTER_RADIUS);
      owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.tinaFilterLowDensitySlider, data.tinaFilterLowDensityREd, "spatialFilterLowDensity", TinaController.SLIDER_SCALE_FILTER_RADIUS);

      data.tinaFilterIndicatorCBx.setSelected(getCurrFlame().isSpatialFilterIndicator());
      data.tinaFilterTypeCmb.setSelectedItem(getCurrFlame().getSpatialFilteringType());
      fillFilterKernelCmb(getCurrFlame().getSpatialFilteringType());
      data.filterKernelCmb.setSelectedItem(getCurrFlame().getSpatialFilterKernel());
      enableFilterUI();

      owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.lowDensityBrightnessSlider, data.lowDensityBrightnessREd, "lowDensityBrightness", TinaController.SLIDER_SCALE_BRIGHTNESS_CONTRAST_VIBRANCY);
      owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.balanceRedSlider, data.balanceRedREd, "balanceRed", TinaController.SLIDER_SCALE_BRIGHTNESS_CONTRAST_VIBRANCY);
      owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.balanceGreenSlider, data.balanceGreenREd, "balanceGreen", TinaController.SLIDER_SCALE_BRIGHTNESS_CONTRAST_VIBRANCY);
      owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.balanceBlueSlider, data.balanceBlueREd, "balanceBlue", TinaController.SLIDER_SCALE_BRIGHTNESS_CONTRAST_VIBRANCY);

      owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.tinaSpatialOversamplingSlider, data.tinaSpatialOversamplingREd, "spatialOversampling", 1.0);
      data.tinaAIPostDenoiserCmb.setSelectedItem(getCurrFlame().getAiPostDenoiser());
      data.tinaAIDenoiserOnlyForCPUCBx.setSelected(getCurrFlame().isPostDenoiserOnlyForCpuRender());
      owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.tinaOptiXDenoiserBlendSlider, data.tinaOptiXDenoiserBlendField, "postOptiXDenoiserBlend", TinaController.SLIDER_SCALE_POST_OPTIX_DENOISER_BLEND);
      owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.foregroundOpacitySlider, data.foregroundOpacityField, "foregroundOpacity", TinaController.SLIDER_SCALE_POST_NOISE_FILTER_THRESHOLD);
      owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.gammaThresholdSlider, data.gammaThresholdREd, "gammaThreshold", TinaController.SLIDER_SCALE_GAMMA_THRESHOLD);
      data.bgTransparencyCBx.setSelected(getCurrFlame().isBGTransparency());
      data.backgroundColorTypeCmb.setSelectedItem(getCurrFlame().getBgColorType());
      enableBGColorUI();

      owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.xFormAntialiasAmountSlider, data.xFormAntialiasAmountREd, "antialiasAmount", TinaController.SLIDER_SCALE_COLOR);
      owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.xFormAntialiasRadiusSlider, data.xFormAntialiasRadiusREd, "antialiasRadius", TinaController.SLIDER_SCALE_COLOR);
      owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.motionBlurLengthSlider, data.motionBlurLengthField, "motionBlurLength", 1.0);
      owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.motionBlurTimeStepSlider, data.motionBlurTimeStepField, "motionBlurTimeStep", TinaController.SLIDER_SCALE_COLOR);
      owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.motionBlurDecaySlider, data.motionBlurDecayField, "motionBlurDecay", TinaController.SLIDER_SCALE_ZOOM);

      owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.deRadiusSlider, data.deRadiusREd, "deRadius", TinaController.SLIDER_SCALE_COLOR);
      owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.deCurveSlider, data.deCurveREd, "deCurve", TinaController.SLIDER_SCALE_COLOR);
      owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.deComparisonLineSlider, data.deComparisonLineREd, "deComparisonLine", TinaController.SLIDER_SCALE_COLOR);

      data.flameFPSField.setValue(getCurrFlame().getFps());
      showPostSymmetryType(getCurrFlame().getPostSymmetryType());
      enablePostSymmetryUI();

      owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.postSymmetryDistanceSlider, data.postSymmetryDistanceREd, "postSymmetryDistance", TinaController.SLIDER_SCALE_CENTRE);
      owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.postSymmetryRotationSlider, data.postSymmetryRotationREd, "postSymmetryRotation", 1.0);
      owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.postSymmetryOrderSlider, data.postSymmetryOrderREd, "postSymmetryOrder", 1.0);
      owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.postSymmetryCentreXSlider, data.postSymmetryCentreXREd, "postSymmetryCentreX", TinaController.SLIDER_SCALE_CENTRE);
      owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.postSymmetryCentreYSlider, data.postSymmetryCentreYREd, "postSymmetryCentreY", TinaController.SLIDER_SCALE_CENTRE);
      owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.postSymmetryAspectSlider, data.postSymmetryAspectREd, "postSymmetryAspect", TinaController.SLIDER_SCALE_CENTRE);
      owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.postSymmetryAngleSlider, data.postSymmetryAngleREd, "postSymmetryAngle", 1.0);
      if (data.postSymmetrySpaceGroupCmb != null) {
        data.postSymmetrySpaceGroupCmb.setSelectedIndex(org.jwildfire.create.tina.render.SpaceGroupSymmetry.clampGroup(getCurrFlame().getPostSymmetrySpaceGroup()) - 1);
        owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.postSymmetryLayersSlider, data.postSymmetryLayersREd, "postSymmetryLayers", 1.0);
        owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.postSymmetryCRatioSlider, data.postSymmetryCRatioREd, "postSymmetryCRatio", TinaController.SLIDER_SCALE_CENTRE);
      }
      if (data.postSymmetryPhasonREd != null) {
        owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.postSymmetryPhasonSlider, data.postSymmetryPhasonREd, "postSymmetryPhason", 100.0);
        owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.postSymmetryPhasonAngleSlider, data.postSymmetryPhasonAngleREd, "postSymmetryPhasonAngle", 1.0);
      }
      if (data.postSymmetryPanREd != null) {
        owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.postSymmetryPanSlider, data.postSymmetryPanREd, "postSymmetryPan", 100.0);
        owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.postSymmetryPanAngleSlider, data.postSymmetryPanAngleREd, "postSymmetryPanAngle", 1.0);
        owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.postSymmetryTiltSlider, data.postSymmetryTiltREd, "postSymmetryTilt", 1.0);
        data.postSymmetryHyperViewCmb.setSelectedItem(getCurrFlame().getPostSymmetryHyperView());
      }
      if (data.postSymmetryHyperPREd != null) {
        owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.postSymmetryHyperPSlider, data.postSymmetryHyperPREd, "postSymmetryHyperP", 1.0);
        owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.postSymmetryHyperQSlider, data.postSymmetryHyperQREd, "postSymmetryHyperQ", 1.0);
      }
      if (data.postSymmetryCutCBx != null) {
        data.postSymmetryCutCBx.setSelected(getCurrFlame().isPostSymmetryCut());
        owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.postSymmetryCutAngleSlider, data.postSymmetryCutAngleREd, "postSymmetryCutAngle", 1.0);
        owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.postSymmetryCutOffsetSlider, data.postSymmetryCutOffsetREd, "postSymmetryCutOffset", 100.0);
        owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.postSymmetryGapSlider, data.postSymmetryGapREd, "postSymmetryGap", 1000.0);
        enablePostSymmetryUI();
      }
      if (data.trailModeCmb != null) {
        data.trailModeCmb.setSelectedItem(getCurrFlame().getTrailMode());
        data.trailPointsCBx.setSelected(getCurrFlame().isTrailPoints());
        owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.trailSamplesSlider, data.trailSamplesREd, "trailSamples", 1.0);
        owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.trailMaxLengthSlider, data.trailMaxLengthREd, "trailMaxLength", TinaController.SLIDER_SCALE_CENTRE);
        owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.trailTailSlider, data.trailTailREd, "trailTail", 100.0);
        owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.trailFadeSlider, data.trailFadeREd, "trailFade", 100.0);
        refreshTrailParams();
        enableTrailUI();
      }
      if (data.reliefEnabledCBx != null) {
        data.reliefEnabledCBx.setSelected(getCurrFlame().isReliefEnabled());
        owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.reliefDepthSlider, data.reliefDepthREd, "reliefDepth", TinaController.SLIDER_SCALE_CENTRE);
        owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.reliefSoftnessSlider, data.reliefSoftnessREd, "reliefSoftness", TinaController.SLIDER_SCALE_CENTRE);
        owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.reliefAmbientSlider, data.reliefAmbientREd, "reliefAmbient", 100.0);
        owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.reliefAzimuthSlider, data.reliefAzimuthREd, "reliefAzimuth", 1.0);
        owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.reliefElevationSlider, data.reliefElevationREd, "reliefElevation", 1.0);
        owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.reliefSpecularSlider, data.reliefSpecularREd, "reliefSpecular", 100.0);
        owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.reliefShininessSlider, data.reliefShininessREd, "reliefShininess", 1.0);
        owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.reliefTintSlider, data.reliefTintREd, "reliefTint", 100.0);
        enableReliefUI();
      }
      if (data.contourModeCmb != null) {
        data.contourModeCmb.setSelectedItem(getCurrFlame().getContourMode());
        data.contourLineColorCmb.setSelectedItem(getCurrFlame().getContourLineColor());
        data.contourPaperCBx.setSelected(getCurrFlame().isContourPaper());
        owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.contourLevelsSlider, data.contourLevelsREd, "contourLevels", 1.0);
        owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.contourSoftnessSlider, data.contourSoftnessREd, "contourSoftness", 10.0);
        owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.contourThresholdSlider, data.contourThresholdREd, "contourThreshold", 100.0);
        owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.contourLineWidthSlider, data.contourLineWidthREd, "contourLineWidth", 10.0);
        enableContourUI();
      }
      if (data.conformalTypeCmb != null) {
        data.conformalTypeCmb.setSelectedItem(getCurrFlame().getConformalType());
        data.conformalCutCBx.setSelected(getCurrFlame().isConformalCut());
        data.conformalEvenCBx.setSelected(getCurrFlame().isConformalEven());
        owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.conformalCentreXSlider, data.conformalCentreXREd, "conformalCentreX", 100.0);
        owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.conformalCentreYSlider, data.conformalCentreYREd, "conformalCentreY", 100.0);
        owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.conformalScaleSlider, data.conformalScaleREd, "conformalScale", 100.0);
        owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.conformalRotationSlider, data.conformalRotationREd, "conformalRotation", 1.0);
        owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.conformalTwistSlider, data.conformalTwistREd, "conformalTwist", 1.0);
        owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.conformalRatioSlider, data.conformalRatioREd, "conformalRatio", 100.0);
        owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.conformalInnerRadiusSlider, data.conformalInnerRadiusREd, "conformalInnerRadius", 100.0);
        owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.conformalZoomSlider, data.conformalZoomREd, "conformalZoom", 100.0);
        owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.conformalPoleXSlider, data.conformalPoleXREd, "conformalPoleX", 100.0);
        owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.conformalPoleYSlider, data.conformalPoleYREd, "conformalPoleY", 100.0);
        enableConformalUI();
      }

      data.stereo3dModeCmb.setSelectedItem(getCurrFlame().getStereo3dMode());
      enableStereo3dUI();
      owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.stereo3dAngleSlider, data.stereo3dAngleREd, "stereo3dAngle", TinaController.SLIDER_SCALE_GAMMA_THRESHOLD);
      owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.stereo3dEyeDistSlider, data.stereo3dEyeDistREd, "stereo3dEyeDist", TinaController.SLIDER_SCALE_GAMMA_THRESHOLD);
      owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.stereo3dFocalOffsetSlider, data.stereo3dFocalOffsetREd, "stereo3dFocalOffset", TinaController.SLIDER_SCALE_GAMMA_THRESHOLD);
      data.stereo3dLeftEyeColorCmb.setSelectedItem(getCurrFlame().getStereo3dLeftEyeColor());
      data.stereo3dRightEyeColorCmb.setSelectedItem(getCurrFlame().getStereo3dRightEyeColor());
      owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.stereo3dInterpolatedImageCountSlider, data.stereo3dInterpolatedImageCountREd, "stereo3dInterpolatedImageCount", 1.0);
      data.stereo3dPreviewCmb.setSelectedItem(getCurrFlame().getStereo3dPreview());
      data.stereo3dSwapSidesCBx.setSelected(getCurrFlame().isStereo3dSwapSides());

      owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.postBlurRadiusSlider, data.postBlurRadiusREd, "postBlurRadius", 1.0);
      owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.postBlurFadeSlider, data.postBlurFadeREd, "postBlurFade", TinaController.SLIDER_SCALE_AMBIENT);
      owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.postBlurFallOffSlider, data.postBlurFallOffREd, "postBlurFallOff", TinaController.SLIDER_SCALE_AMBIENT);
      owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.tinaZBufferScaleSlider, data.tinaZBufferScaleREd, "zBufferScale", TinaController.SLIDER_SCALE_CENTRE);
      owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.tinaZBufferBiasSlider, data.tinaZBufferBiasREd, "zBufferBias", TinaController.SLIDER_SCALE_CENTRE);
      owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.tinaZBufferShiftSlider, data.tinaZBufferShiftREd, "zBufferShift", TinaController.SLIDER_SCALE_CENTRE);
      data.tinaZBufferFilename1.setSelected(getCurrFlame().getZBufferFilename() == ZBufferFilename.PRE_ZBUF);
      data.tinaZBufferFilename2.setSelected(getCurrFlame().getZBufferFilename() == ZBufferFilename.POST_DEPTH);

      setupDOFParamsControls(getCurrFlame().getCamDOFShape());
      data.dofDOFShapeCmb.setSelectedItem(getCurrFlame().getCamDOFShape());
      refreshBokehParams();

      refreshSolidRenderSettingsUI();
    }
    finally {
      setNoRefresh(oldNoRefrsh);
    }
    refreshVisualCamValues();
  }

  private void refreshSolidRenderingSelectedMaterialCmb() {
    refreshSelectItemCmb(getCurrFlame().getSolidRenderSettings().getMaterials(), data.tinaSolidRenderingSelectedMaterialCmb, "Material ");
  }

  private void refreshSelectItemCmb(List<?> items, JComboBox cmb, String itemPrefix) {
    boolean oldNoRefresh = isNoRefresh();
    setNoRefresh(true);
    try {
      if (items.size() != cmb.getItemCount()) {
        int selected = cmb.getSelectedIndex();
        cmb.removeAllItems();
        for (int i = 0; i < items.size(); i++) {
          cmb.addItem(itemPrefix + String.valueOf(i));
        }
        if (selected < 0 && items.size() > 0) {
          selected = 0;
        }
        else if (selected >= items.size()) {
          selected = items.size() - 1;
        }
        cmb.setSelectedIndex(selected);
      }
    }
    finally {
      setNoRefresh(oldNoRefresh);
    }
  }

  private void refreshSolidRenderingSelectedLightCmb() {
    refreshSelectItemCmb(getCurrFlame().getSolidRenderSettings().getLights(), data.tinaSolidRenderingSelectedLightCmb, "Light ");
  }

  private int getSolidRenderingSelectedLightIndex() {
    return data.tinaSolidRenderingSelectedLightCmb.getSelectedIndex();
  }

  private DistantLight getSolidRenderingSelectedLight() {
    Flame flame = getCurrFlame();
    if (flame != null) {
      SolidRenderSettings settings = flame.getSolidRenderSettings();
      int idx = getSolidRenderingSelectedLightIndex();
      if (idx >= 0 && idx < settings.getLights().size()) {
        return settings.getLights().get(idx);
      }
    }
    return null;
  }

  private int getSolidRenderingSelectedMaterialIndex() {
    return data.tinaSolidRenderingSelectedMaterialCmb.getSelectedIndex();
  }

  private MaterialSettings getSolidRenderingSelectedMaterial() {
    Flame flame = getCurrFlame();
    if (flame != null) {
      SolidRenderSettings settings = flame.getSolidRenderSettings();
      int idx = getSolidRenderingSelectedMaterialIndex();
      if (idx >= 0 && idx < settings.getMaterials().size()) {
        return settings.getMaterials().get(idx);
      }
    }
    return null;
  }

  private void refreshSolidRenderLightColorIndicator() {
    DistantLight light = getSolidRenderingSelectedLight();
    Color color = (light != null) ? new Color(Tools.roundColor(light.getRed() * GammaCorrectionFilter.COLORSCL),
        Tools.roundColor(light.getGreen() * GammaCorrectionFilter.COLORSCL), Tools.roundColor(light.getBlue() * GammaCorrectionFilter.COLORSCL)) : Color.BLACK;
    data.tinaSolidRenderingLightColorBtn.setBackground(color);
  }

  private void refreshSolidRenderMaterialSpecularColorIndicator() {
    MaterialSettings material = getSolidRenderingSelectedMaterial();
    Color color = (material != null) ? new Color(Tools.roundColor(material.getPhongRed() * GammaCorrectionFilter.COLORSCL),
        Tools.roundColor(material.getPhongGreen() * GammaCorrectionFilter.COLORSCL), Tools.roundColor(material.getPhongBlue() * GammaCorrectionFilter.COLORSCL)) : Color.BLACK;
    data.tinaSolidRenderingMaterialSpecularColorBtn.setBackground(color);
  }

  private void refreshSolidRenderSettingsUI() {
    refreshSolidRenderingGlobals();
    refreshSolidRenderingLightControls();
    refreshSolidRenderingMaterialControls();
  }

  private void enableBokehPanels() {
    if (getCurrFlame() != null) {
      SolidRenderSettings settings = getCurrFlame().getSolidRenderSettings();
      data.postBokehSettingsPnl.setEnabled(settings.isSolidRenderingEnabled());
      data.bokehSettingsPnl.setEnabled(!settings.isSolidRenderingEnabled());
      JTabbedPane parent = (JTabbedPane) data.bokehSettingsPnl.getParent();
      // only the following sequence of commands seems to actually work, i.e.: both select the tab and display its contents
      if (settings.isSolidRenderingEnabled() && parent.getSelectedIndex() == 2) {
        parent.setSelectedIndex(1);
      }
      else if (!settings.isSolidRenderingEnabled() && parent.getSelectedIndex() == 1) {
        parent.setSelectedIndex(2);
      }
      parent.setEnabledAt(1, !settings.isSolidRenderingEnabled());
      parent.setEnabledAt(2, settings.isSolidRenderingEnabled());
      parent.setSelectedIndex(0);
      // end of sequence
    }
  }

  private void refreshSolidRenderingGlobals() {
    enableBokehPanels();
    SolidRenderSettings settings = getCurrFlame().getSolidRenderSettings();
    data.solidRenderingToggleBtn.setSelected(settings.isSolidRenderingEnabled());
    data.tinaSolidRenderingEnableAOCBx.setSelected(settings.isAoEnabled());

    owner.getFrameControlsUtil().updateControl(settings, data.tinaSolidRenderingAOIntensitySlider, data.tinaSolidRenderingAOIntensityREd, "aoIntensity", TinaController.SLIDER_SCALE_CENTRE);
    owner.getFrameControlsUtil().updateControl(settings, data.tinaSolidRenderingAOSearchRadiusSlider, data.tinaSolidRenderingAOSearchRadiusREd, "aoSearchRadius", TinaController.SLIDER_SCALE_CENTRE);
    owner.getFrameControlsUtil().updateControl(settings, data.tinaSolidRenderingAOBlurRadiusSlider, data.tinaSolidRenderingAOBlurRadiusREd, "aoBlurRadius", TinaController.SLIDER_SCALE_CENTRE);
    owner.getFrameControlsUtil().updateControl(settings, data.tinaSolidRenderingAOFalloffSlider, data.tinaSolidRenderingAOFalloffREd, "aoFalloff", TinaController.SLIDER_SCALE_CENTRE);
    owner.getFrameControlsUtil().updateControl(settings, data.tinaSolidRenderingAORadiusSamplesSlider, data.tinaSolidRenderingAORadiusSamplesREd, "aoRadiusSamples", 1.0);
    owner.getFrameControlsUtil().updateControl(settings, data.tinaSolidRenderingAOAzimuthSamplesSlider, data.tinaSolidRenderingAOAzimuthSamplesREd, "aoAzimuthSamples", 1.0);
    owner.getFrameControlsUtil().updateControl(settings, data.tinaSolidRenderingAOAffectDiffuseSlider, data.tinaSolidRenderingAOAffectDiffuseREd, "aoAffectDiffuse", TinaController.SLIDER_SCALE_CENTRE);
    data.tinaSolidRenderingShadowTypeCmb.setSelectedItem(settings.getShadowType());
    data.tinaSolidRenderingShadowmapSizeCmb.setSelectedItem(String.valueOf(settings.getShadowmapSize()));
    if (data.tinaSolidRenderingShadowmapSizeCmb.getSelectedIndex() < 0) {
      data.tinaSolidRenderingShadowmapSizeCmb.setSelectedIndex(0);
    }
    owner.getFrameControlsUtil().updateControl(settings, data.tinaSolidRenderingShadowSmoothRadiusSlider, data.tinaSolidRenderingShadowSmoothRadiusREd, "shadowSmoothRadius", TinaController.SLIDER_SCALE_CENTRE);
    owner.getFrameControlsUtil().updateControl(settings, data.tinaSolidRenderingShadowmapBiasSlider, data.tinaSolidRenderingShadowmapBiasREd, "shadowmapBias", TinaController.SLIDER_SCALE_CENTRE);

    owner.getFrameControlsUtil().updateControl(settings, data.postBokehIntensitySlider, data.postBokehIntensityREd, "postBokehIntensity", TinaController.SLIDER_SCALE_CENTRE);
    owner.getFrameControlsUtil().updateControl(settings, data.postBokehBrightnessSlider, data.postBokehBrightnessREd, "postBokehBrightness", TinaController.SLIDER_SCALE_CENTRE);
    owner.getFrameControlsUtil().updateControl(settings, data.postBokehSizeSlider, data.postBokehSizeREd, "postBokehSize", TinaController.SLIDER_SCALE_CENTRE);
    owner.getFrameControlsUtil().updateControl(settings, data.postBokehActivationSlider, data.postBokehActivationREd, "postBokehActivation", TinaController.SLIDER_SCALE_CENTRE);
    data.postBokehFilterKernelCmb.setSelectedItem(settings.getPostBokehFilterKernel());
  }

  private void refreshSolidRenderingMaterialControls() {
    MaterialSettings material = getSolidRenderingSelectedMaterial();
    if (material != null) {
      owner.getFrameControlsUtil().updateControl(material, data.tinaSolidRenderingMaterialDiffuseSlider, data.tinaSolidRenderingMaterialDiffuseREd, "diffuse", TinaController.SLIDER_SCALE_CENTRE);
      owner.getFrameControlsUtil().updateControl(material, data.tinaSolidRenderingMaterialAmbientSlider, data.tinaSolidRenderingMaterialAmbientREd, "ambient", TinaController.SLIDER_SCALE_CENTRE);
      owner.getFrameControlsUtil().updateControl(material, data.tinaSolidRenderingMaterialSpecularSlider, data.tinaSolidRenderingMaterialSpecularREd, "phong", TinaController.SLIDER_SCALE_CENTRE);
      owner.getFrameControlsUtil().updateControl(material, data.tinaSolidRenderingMaterialSpecularSharpnessSlider, data.tinaSolidRenderingMaterialSpecularSharpnessREd, "phongSize", TinaController.SLIDER_SCALE_CENTRE);
      data.tinaSolidRenderingMaterialDiffuseResponseCmb.setSelectedItem(material.getLightDiffFunc());
      owner.getFrameControlsUtil().updateControl(material, data.tinaSolidRenderingMaterialReflectionMapIntensitySlider, data.tinaSolidRenderingMaterialReflectionMapIntensityREd, "reflMapIntensity", TinaController.SLIDER_SCALE_CENTRE);
      data.tinaSolidRenderingMaterialReflectionMappingCmb.setSelectedItem(material.getReflectionMapping());
    }
    refreshSolidRenderMaterialSpecularColorIndicator();
  }

  private void refreshLightPosControls(DistantLight light) {
    owner.getFrameControlsUtil().updateControl(light, data.tinaSolidRenderingLightAltitudeSlider, data.tinaSolidRenderingLightAltitudeREd, "altitude", TinaController.SLIDER_SCALE_CENTRE);
    owner.getFrameControlsUtil().updateControl(light, data.tinaSolidRenderingLightAzimuthSlider, data.tinaSolidRenderingLightAzimuthREd, "azimuth", TinaController.SLIDER_SCALE_CENTRE);
  }

  private void refreshSolidRenderingLightControls() {
    DistantLight light = getSolidRenderingSelectedLight();
    if (light != null) {
      refreshLightPosControls(light);
      data.tinaSolidRenderingLightCastShadowsCBx.setSelected(light.isCastShadows());
      owner.getFrameControlsUtil().updateControl(light, data.tinaSolidRenderingLightIntensitySlider, data.tinaSolidRenderingLightIntensityREd, "intensity", TinaController.SLIDER_SCALE_CENTRE);
      owner.getFrameControlsUtil().updateControl(light, data.tinaSolidRenderingShadowIntensitySlider, data.tinaSolidRenderingShadowIntensityREd, "shadowIntensity", TinaController.SLIDER_SCALE_CENTRE);
    }
    refreshSolidRenderLightColorIndicator();
  }

  private void refreshBokehParams() {
    owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.dofDOFScaleSlider, data.dofDOFScaleREd, "camDOFScale", TinaController.SLIDER_SCALE_ZOOM);
    owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.dofDOFAngleSlider, data.dofDOFAngleREd, "camDOFAngle", TinaController.SLIDER_SCALE_ZOOM);
    owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.dofDOFFadeSlider, data.dofDOFFadeREd, "camDOFFade", TinaController.SLIDER_SCALE_ZOOM);
    owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.dofDOFParam1Slider, data.dofDOFParam1REd, "camDOFParam1", TinaController.SLIDER_SCALE_ZOOM);
    owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.dofDOFParam2Slider, data.dofDOFParam2REd, "camDOFParam2", TinaController.SLIDER_SCALE_ZOOM);
    owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.dofDOFParam3Slider, data.dofDOFParam3REd, "camDOFParam3", TinaController.SLIDER_SCALE_ZOOM);
    owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.dofDOFParam4Slider, data.dofDOFParam4REd, "camDOFParam4", TinaController.SLIDER_SCALE_ZOOM);
    owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.dofDOFParam5Slider, data.dofDOFParam5REd, "camDOFParam5", TinaController.SLIDER_SCALE_ZOOM);
    owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.dofDOFParam6Slider, data.dofDOFParam6REd, "camDOFParam6", TinaController.SLIDER_SCALE_ZOOM);
  }

  private void setupDOFParamsControls(DOFBlurShapeType pShapeType) {
    List<String> paramNames = pShapeType.getDOFBlurShape().getParamNames();
    for (int i = 0; i < dofParamControls.size(); i++) {
      DOFParamControl ctrl = dofParamControls.get(i);
      if (i < paramNames.size()) {
        String name = paramNames.get(i);
        name = name.substring(0, 1).toUpperCase() + name.substring(1, name.length());
        ctrl.setLabel(name);
        ctrl.setVisible(true);
      }
      else {
        ctrl.setVisible(false);
      }
    }
  }

  public void refreshVisualCamValues() {
    boolean oldNoRefrsh = isNoRefresh();
    setNoRefresh(true);
    try {
      owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.cameraRollSlider, data.cameraRollREd, "camRoll", 1.0);
      owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.cameraPitchSlider, data.cameraPitchREd, "camPitch", 1.0);
      owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.cameraYawSlider, data.cameraYawREd, "camYaw", 1.0);
      owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.cameraBankSlider, data.cameraBankREd, "camBank", 1.0);
      owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.cameraCentreXSlider, data.cameraCentreXREd, "centreX", TinaController.SLIDER_SCALE_CENTRE);
      owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.cameraCentreYSlider, data.cameraCentreYREd, "centreY", TinaController.SLIDER_SCALE_CENTRE);
      owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.pixelsPerUnitSlider, data.pixelsPerUnitREd, "pixelsPerUnit", 1.0);
      owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.focusXSlider, data.focusXREd, "focusX", TinaController.SLIDER_SCALE_ZPOS);
      owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.focusYSlider, data.focusYREd, "focusY", TinaController.SLIDER_SCALE_ZPOS);
      owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.focusZSlider, data.focusZREd, "focusZ", TinaController.SLIDER_SCALE_ZPOS);
      owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.dimishZSlider, data.dimishZREd, "dimishZ", TinaController.SLIDER_SCALE_ZPOS);
      owner.getFrameControlsUtil().updateControl(getCurrFlame(), data.dimZDistanceSlider, data.dimZDistanceREd, "dimZDistance", TinaController.SLIDER_SCALE_ZPOS);
      refreshDimishZColorIndicator();
    }
    finally {
      setNoRefresh(oldNoRefrsh);
    }
  }

  private void refreshDimishZColorIndicator() {
    Color color = getCurrFlame() != null ? new Color(getCurrFlame().getDimishZRed(),
        getCurrFlame().getDimishZGreen(), getCurrFlame().getDimishZBlue()) : Color.BLACK;
    data.dimishZColorButton.setBackground(color);
  }

  public void dimishZColorBtn_clicked() {
    if (getCurrFlame() != null) {
      ResourceManager rm = ResourceManager.all(FilePropertyEditor.class);
      String title = rm.getString("ColorPropertyEditor.title");

      Color selectedColor = JColorChooser.showDialog(rootPanel, title, new Color(getCurrFlame().getDimishZRed(),
          getCurrFlame().getDimishZGreen(), getCurrFlame().getDimishZBlue()));
      if (selectedColor != null) {
        getCurrFlame().setDimishZRed(selectedColor.getRed());
        getCurrFlame().setDimishZGreen(selectedColor.getGreen());
        getCurrFlame().setDimishZBlue(selectedColor.getBlue());
        refreshDimishZColorIndicator();
        owner.refreshFlameImage(true, false, 1, true, false);
      }
    }
  }

  public void motionBlurLengthREd_changed() {
    flameTextFieldChanged(data.motionBlurLengthSlider, data.motionBlurLengthField, "motionBlurLength", 1.0, false);
  }

  public void flameFPSField_changed() {
    flameTextFieldChanged(null, data.flameFPSField, "fps", 1.0, false);
  }

  public void motionBlurLengthSlider_changed(ChangeEvent e) {
    flameSliderChanged(data.motionBlurLengthSlider, data.motionBlurLengthField, "motionBlurLength", 1.0, false);
  }

  public void motionBlurTimeStepREd_changed() {
    flameTextFieldChanged(data.motionBlurTimeStepSlider, data.motionBlurTimeStepField, "motionBlurTimeStep", TinaController.SLIDER_SCALE_COLOR, false);
  }

  public void motionBlurTimeStepSlider_changed(ChangeEvent e) {
    flameSliderChanged(data.motionBlurTimeStepSlider, data.motionBlurTimeStepField, "motionBlurTimeStep", TinaController.SLIDER_SCALE_COLOR, false);
  }

  public void motionBlurDecayREd_changed() {
    flameTextFieldChanged(data.motionBlurDecaySlider, data.motionBlurDecayField, "motionBlurDecay", TinaController.SLIDER_SCALE_ZOOM, false);
  }

  public void motionBlurDecaySlider_changed(ChangeEvent e) {
    flameSliderChanged(data.motionBlurDecaySlider, data.motionBlurDecayField, "motionBlurDecay", TinaController.SLIDER_SCALE_ZOOM, false);
  }

  /** the group last chosen in each family, so switching families and back keeps the choice */
  private final java.util.Map<PostSymmetryFamily, PostSymmetryType> postSymmetryLastMember = new java.util.EnumMap<PostSymmetryFamily, PostSymmetryType>(PostSymmetryFamily.class);

  /** the family box: picks the family's last chosen group (or its default) */
  public void postSymmetryCmb_changed() {
    if (!isNoRefresh()) {
      Flame flame = getCurrFlame();
      Object sel = data.postSymmetryTypeCmb.getSelectedItem();
      if (flame != null && sel instanceof PostSymmetryFamily && sel != PostSymmetryFamily.of(flame.getPostSymmetryType())) {
        PostSymmetryFamily family = (PostSymmetryFamily) sel;
        PostSymmetryType type = postSymmetryLastMember.get(family);
        if (type == null) {
          type = family.getDefaultType();
        }
        setPostSymmetryType(flame, type);
      }
    }
  }

  /** the group box of the family */
  public void postSymmetryMemberCmb_changed() {
    if (!isNoRefresh()) {
      Flame flame = getCurrFlame();
      Object sel = data.postSymmetryMemberCmb != null ? data.postSymmetryMemberCmb.getSelectedItem() : null;
      if (flame != null && sel instanceof PostSymmetryFamily.Member && ((PostSymmetryFamily.Member) sel).getType() != flame.getPostSymmetryType()) {
        setPostSymmetryType(flame, ((PostSymmetryFamily.Member) sel).getType());
      }
    }
  }

  /** sets the type of the flame and shows it in both boxes */
  public void setPostSymmetryType(Flame flame, PostSymmetryType type) {
    owner.saveUndoPoint();
    flame.setPostSymmetryType(type);
    postSymmetryLastMember.put(PostSymmetryFamily.of(type), type);
    showPostSymmetryType(type);
    enablePostSymmetryUI();
    owner.refreshFlameImage(true, false, 1, true, false);
  }

  /** shows a type in the family box and the group box, without changing the flame */
  private void showPostSymmetryType(PostSymmetryType type) {
    PostSymmetryFamily family = PostSymmetryFamily.of(type);
    boolean oldNoRefresh = isNoRefresh();
    setNoRefresh(true);
    try {
      data.postSymmetryTypeCmb.setSelectedItem(family);
      if (data.postSymmetryMemberCmb != null) {
        javax.swing.JComboBox cmb = data.postSymmetryMemberCmb;
        boolean same = cmb.getItemCount() > 0 && cmb.getItemAt(0) instanceof PostSymmetryFamily.Member
            && PostSymmetryFamily.of(((PostSymmetryFamily.Member) cmb.getItemAt(0)).getType()) == family && cmb.getItemCount() == family.getMembers().size();
        if (!same) {
          cmb.removeAllItems();
          for (PostSymmetryFamily.Member member : family.getMembers()) {
            cmb.addItem(member);
          }
        }
        for (int i = 0; i < cmb.getItemCount(); i++) {
          if (((PostSymmetryFamily.Member) cmb.getItemAt(i)).getType() == type) {
            cmb.setSelectedIndex(i);
            break;
          }
        }
      }
    }
    finally {
      setNoRefresh(oldNoRefresh);
    }
  }

  public void postSymmetryDistanceREd_changed() {
    flameTextFieldChanged(data.postSymmetryDistanceSlider, data.postSymmetryDistanceREd, "postSymmetryDistance", TinaController.SLIDER_SCALE_CENTRE, false);
  }

  public void postSymmetryDistanceSlider_changed(ChangeEvent e) {
    flameSliderChanged(data.postSymmetryDistanceSlider, data.postSymmetryDistanceREd, "postSymmetryDistance", TinaController.SLIDER_SCALE_CENTRE, false);
  }

  public void postSymmetryRotationREd_changed() {
    flameTextFieldChanged(data.postSymmetryRotationSlider, data.postSymmetryRotationREd, "postSymmetryRotation", 1.0, false);
  }

  public void postSymmetryRotationSlider_changed(ChangeEvent e) {
    flameSliderChanged(data.postSymmetryRotationSlider, data.postSymmetryRotationREd, "postSymmetryRotation", 1.0, false);
  }

  public void postSymmetryCentreXREd_changed() {
    flameTextFieldChanged(data.postSymmetryCentreXSlider, data.postSymmetryCentreXREd, "postSymmetryCentreX", TinaController.SLIDER_SCALE_CENTRE, false);
  }

  public void postSymmetryCentreXSlider_changed(ChangeEvent e) {
    flameSliderChanged(data.postSymmetryCentreXSlider, data.postSymmetryCentreXREd, "postSymmetryCentreX", TinaController.SLIDER_SCALE_CENTRE, false);
  }

  public void postSymmetryCentreYREd_changed() {
    flameTextFieldChanged(data.postSymmetryCentreYSlider, data.postSymmetryCentreYREd, "postSymmetryCentreY", TinaController.SLIDER_SCALE_CENTRE, false);
  }

  public void postSymmetryCentreYSlider_changed(ChangeEvent e) {
    flameSliderChanged(data.postSymmetryCentreYSlider, data.postSymmetryCentreYREd, "postSymmetryCentreY", TinaController.SLIDER_SCALE_CENTRE, false);
  }

  public void postSymmetryAspectREd_changed() {
    flameTextFieldChanged(data.postSymmetryAspectSlider, data.postSymmetryAspectREd, "postSymmetryAspect", TinaController.SLIDER_SCALE_CENTRE, false);
  }

  public void postSymmetryAspectSlider_changed(ChangeEvent e) {
    flameSliderChanged(data.postSymmetryAspectSlider, data.postSymmetryAspectREd, "postSymmetryAspect", TinaController.SLIDER_SCALE_CENTRE, false);
  }

  public void postSymmetryAngleREd_changed() {
    flameTextFieldChanged(data.postSymmetryAngleSlider, data.postSymmetryAngleREd, "postSymmetryAngle", 1.0, false);
  }

  public void postSymmetryAngleSlider_changed(ChangeEvent e) {
    flameSliderChanged(data.postSymmetryAngleSlider, data.postSymmetryAngleREd, "postSymmetryAngle", 1.0, false);
  }

  public void trailSamplesREd_changed() {
    flameTextFieldChanged(data.trailSamplesSlider, data.trailSamplesREd, "trailSamples", 1.0, false);
  }

  public void trailSamplesSlider_changed(ChangeEvent e) {
    flameSliderChanged(data.trailSamplesSlider, data.trailSamplesREd, "trailSamples", 1.0, false);
  }

  public void trailSamplesREd_reset() {
    flameTextFieldReset(data.trailSamplesSlider, data.trailSamplesREd, "trailSamples", 1.0, false);
  }

  public void trailMaxLengthREd_changed() {
    flameTextFieldChanged(data.trailMaxLengthSlider, data.trailMaxLengthREd, "trailMaxLength", TinaController.SLIDER_SCALE_CENTRE, false);
  }

  public void trailMaxLengthSlider_changed(ChangeEvent e) {
    flameSliderChanged(data.trailMaxLengthSlider, data.trailMaxLengthREd, "trailMaxLength", TinaController.SLIDER_SCALE_CENTRE, false);
  }

  public void trailMaxLengthREd_reset() {
    flameTextFieldReset(data.trailMaxLengthSlider, data.trailMaxLengthREd, "trailMaxLength", TinaController.SLIDER_SCALE_CENTRE, false);
  }

  public void trailTailREd_changed() {
    flameTextFieldChanged(data.trailTailSlider, data.trailTailREd, "trailTail", 100.0, false);
  }

  public void trailTailSlider_changed(ChangeEvent e) {
    flameSliderChanged(data.trailTailSlider, data.trailTailREd, "trailTail", 100.0, false);
  }

  public void trailTailREd_reset() {
    flameTextFieldReset(data.trailTailSlider, data.trailTailREd, "trailTail", 100.0, false);
  }

  public void trailFadeREd_changed() {
    flameTextFieldChanged(data.trailFadeSlider, data.trailFadeREd, "trailFade", 100.0, false);
  }

  public void trailFadeSlider_changed(ChangeEvent e) {
    flameSliderChanged(data.trailFadeSlider, data.trailFadeREd, "trailFade", 100.0, false);
  }

  public void trailFadeREd_reset() {
    flameTextFieldReset(data.trailFadeSlider, data.trailFadeREd, "trailFade", 100.0, false);
  }

  public void trailParam1REd_changed() {
    flameTextFieldChanged(data.trailParam1Slider, data.trailParam1REd, "trailParam1", TinaController.SLIDER_SCALE_CENTRE, false);
  }

  public void trailParam1Slider_changed(ChangeEvent e) {
    flameSliderChanged(data.trailParam1Slider, data.trailParam1REd, "trailParam1", TinaController.SLIDER_SCALE_CENTRE, false);
  }

  public void trailParam1REd_reset() {
    Flame flame = getCurrFlame();
    if (flame != null && flame.getTrailMode() != null) {
      flame.setTrailParam1(flame.getTrailMode().getParam1Default());
      refreshTrailParams();
      owner.refreshFlameImage(true, false, 1, true, false);
    }
  }

  public void trailParam2REd_changed() {
    flameTextFieldChanged(data.trailParam2Slider, data.trailParam2REd, "trailParam2", TinaController.SLIDER_SCALE_CENTRE, false);
  }

  public void trailParam2Slider_changed(ChangeEvent e) {
    flameSliderChanged(data.trailParam2Slider, data.trailParam2REd, "trailParam2", TinaController.SLIDER_SCALE_CENTRE, false);
  }

  public void trailParam2REd_reset() {
    Flame flame = getCurrFlame();
    if (flame != null && flame.getTrailMode() != null) {
      flame.setTrailParam2(flame.getTrailMode().getParam2Default());
      refreshTrailParams();
      owner.refreshFlameImage(true, false, 1, true, false);
    }
  }

  /** the two mode settings: values and labels for the current trail mode */
  public void refreshTrailParams() {
    Flame flame = getCurrFlame();
    if (flame == null || data.trailParam1REd == null) {
      return;
    }
    owner.getFrameControlsUtil().updateControl(flame, data.trailParam1Slider, data.trailParam1REd, "trailParam1", TinaController.SLIDER_SCALE_CENTRE);
    owner.getFrameControlsUtil().updateControl(flame, data.trailParam2Slider, data.trailParam2REd, "trailParam2", TinaController.SLIDER_SCALE_CENTRE);
    TrailMode mode = flame.getTrailMode() != null ? flame.getTrailMode() : TrailMode.OFF;
    data.trailParam1Lbl.setText(mode.getParam1Name().length() > 0 ? mode.getParam1Name() : "Param 1");
    data.trailParam2Lbl.setText(mode.getParam2Name().length() > 0 ? mode.getParam2Name() : "Param 2");
  }

  public void reliefDepthREd_changed() {
    flameTextFieldChanged(data.reliefDepthSlider, data.reliefDepthREd, "reliefDepth", TinaController.SLIDER_SCALE_CENTRE, false);
  }

  public void reliefDepthSlider_changed(ChangeEvent e) {
    flameSliderChanged(data.reliefDepthSlider, data.reliefDepthREd, "reliefDepth", TinaController.SLIDER_SCALE_CENTRE, false);
  }

  public void reliefDepthREd_reset() {
    flameTextFieldReset(data.reliefDepthSlider, data.reliefDepthREd, "reliefDepth", TinaController.SLIDER_SCALE_CENTRE, false);
  }

  public void reliefSoftnessREd_changed() {
    flameTextFieldChanged(data.reliefSoftnessSlider, data.reliefSoftnessREd, "reliefSoftness", TinaController.SLIDER_SCALE_CENTRE, false);
  }

  public void reliefSoftnessSlider_changed(ChangeEvent e) {
    flameSliderChanged(data.reliefSoftnessSlider, data.reliefSoftnessREd, "reliefSoftness", TinaController.SLIDER_SCALE_CENTRE, false);
  }

  public void reliefSoftnessREd_reset() {
    flameTextFieldReset(data.reliefSoftnessSlider, data.reliefSoftnessREd, "reliefSoftness", TinaController.SLIDER_SCALE_CENTRE, false);
  }

  public void reliefAmbientREd_changed() {
    flameTextFieldChanged(data.reliefAmbientSlider, data.reliefAmbientREd, "reliefAmbient", 100.0, false);
  }

  public void reliefAmbientSlider_changed(ChangeEvent e) {
    flameSliderChanged(data.reliefAmbientSlider, data.reliefAmbientREd, "reliefAmbient", 100.0, false);
  }

  public void reliefAmbientREd_reset() {
    flameTextFieldReset(data.reliefAmbientSlider, data.reliefAmbientREd, "reliefAmbient", 100.0, false);
  }

  public void reliefAzimuthREd_changed() {
    flameTextFieldChanged(data.reliefAzimuthSlider, data.reliefAzimuthREd, "reliefAzimuth", 1.0, false);
  }

  public void reliefAzimuthSlider_changed(ChangeEvent e) {
    flameSliderChanged(data.reliefAzimuthSlider, data.reliefAzimuthREd, "reliefAzimuth", 1.0, false);
  }

  public void reliefAzimuthREd_reset() {
    flameTextFieldReset(data.reliefAzimuthSlider, data.reliefAzimuthREd, "reliefAzimuth", 1.0, false);
  }

  public void reliefElevationREd_changed() {
    flameTextFieldChanged(data.reliefElevationSlider, data.reliefElevationREd, "reliefElevation", 1.0, false);
  }

  public void reliefElevationSlider_changed(ChangeEvent e) {
    flameSliderChanged(data.reliefElevationSlider, data.reliefElevationREd, "reliefElevation", 1.0, false);
  }

  public void reliefElevationREd_reset() {
    flameTextFieldReset(data.reliefElevationSlider, data.reliefElevationREd, "reliefElevation", 1.0, false);
  }

  public void reliefSpecularREd_changed() {
    flameTextFieldChanged(data.reliefSpecularSlider, data.reliefSpecularREd, "reliefSpecular", 100.0, false);
  }

  public void reliefSpecularSlider_changed(ChangeEvent e) {
    flameSliderChanged(data.reliefSpecularSlider, data.reliefSpecularREd, "reliefSpecular", 100.0, false);
  }

  public void reliefSpecularREd_reset() {
    flameTextFieldReset(data.reliefSpecularSlider, data.reliefSpecularREd, "reliefSpecular", 100.0, false);
  }

  public void reliefShininessREd_changed() {
    flameTextFieldChanged(data.reliefShininessSlider, data.reliefShininessREd, "reliefShininess", 1.0, false);
  }

  public void reliefShininessSlider_changed(ChangeEvent e) {
    flameSliderChanged(data.reliefShininessSlider, data.reliefShininessREd, "reliefShininess", 1.0, false);
  }

  public void reliefShininessREd_reset() {
    flameTextFieldReset(data.reliefShininessSlider, data.reliefShininessREd, "reliefShininess", 1.0, false);
  }

  public void reliefTintREd_changed() {
    flameTextFieldChanged(data.reliefTintSlider, data.reliefTintREd, "reliefTint", 100.0, false);
  }

  public void reliefTintSlider_changed(ChangeEvent e) {
    flameSliderChanged(data.reliefTintSlider, data.reliefTintREd, "reliefTint", 100.0, false);
  }

  public void reliefTintREd_reset() {
    flameTextFieldReset(data.reliefTintSlider, data.reliefTintREd, "reliefTint", 100.0, false);
  }

  public void reliefEnabledCBx_changed() {
    if (!isNoRefresh()) {
      Flame flame = getCurrFlame();
      if (flame != null && flame.isReliefEnabled() != data.reliefEnabledCBx.isSelected()) {
        owner.saveUndoPoint();
        flame.setReliefEnabled(data.reliefEnabledCBx.isSelected());
        enableReliefUI();
        owner.refreshFlameImage(true, false, 1, true, false);
      }
    }
  }

  public void enableReliefUI() {
    if (data.reliefEnabledCBx == null) {
      return;
    }
    boolean enabled = getCurrFlame() != null;
    boolean on = enabled && getCurrFlame().isReliefEnabled();
    data.reliefEnabledCBx.setEnabled(enabled);
    enableControl(data.reliefDepthREd, !on);
    enableControl(data.reliefSoftnessREd, !on);
    enableControl(data.reliefAmbientREd, !on);
    enableControl(data.reliefAzimuthREd, !on);
    enableControl(data.reliefElevationREd, !on);
    enableControl(data.reliefSpecularREd, !on);
    enableControl(data.reliefShininessREd, !on);
    enableControl(data.reliefTintREd, !on);
  }

  public void contourLevelsREd_changed() {
    flameTextFieldChanged(data.contourLevelsSlider, data.contourLevelsREd, "contourLevels", 1.0, false);
  }

  public void contourLevelsSlider_changed(ChangeEvent e) {
    flameSliderChanged(data.contourLevelsSlider, data.contourLevelsREd, "contourLevels", 1.0, false);
  }

  public void contourLevelsREd_reset() {
    flameTextFieldReset(data.contourLevelsSlider, data.contourLevelsREd, "contourLevels", 1.0, false);
  }

  public void contourSoftnessREd_changed() {
    flameTextFieldChanged(data.contourSoftnessSlider, data.contourSoftnessREd, "contourSoftness", 10.0, false);
  }

  public void contourSoftnessSlider_changed(ChangeEvent e) {
    flameSliderChanged(data.contourSoftnessSlider, data.contourSoftnessREd, "contourSoftness", 10.0, false);
  }

  public void contourSoftnessREd_reset() {
    flameTextFieldReset(data.contourSoftnessSlider, data.contourSoftnessREd, "contourSoftness", 10.0, false);
  }

  public void contourThresholdREd_changed() {
    flameTextFieldChanged(data.contourThresholdSlider, data.contourThresholdREd, "contourThreshold", 100.0, false);
  }

  public void contourThresholdSlider_changed(ChangeEvent e) {
    flameSliderChanged(data.contourThresholdSlider, data.contourThresholdREd, "contourThreshold", 100.0, false);
  }

  public void contourThresholdREd_reset() {
    flameTextFieldReset(data.contourThresholdSlider, data.contourThresholdREd, "contourThreshold", 100.0, false);
  }

  public void contourLineWidthREd_changed() {
    flameTextFieldChanged(data.contourLineWidthSlider, data.contourLineWidthREd, "contourLineWidth", 10.0, false);
  }

  public void contourLineWidthSlider_changed(ChangeEvent e) {
    flameSliderChanged(data.contourLineWidthSlider, data.contourLineWidthREd, "contourLineWidth", 10.0, false);
  }

  public void contourLineWidthREd_reset() {
    flameTextFieldReset(data.contourLineWidthSlider, data.contourLineWidthREd, "contourLineWidth", 10.0, false);
  }

  public void conformalCentreXREd_changed() {
    flameTextFieldChanged(data.conformalCentreXSlider, data.conformalCentreXREd, "conformalCentreX", 100.0, false);
  }

  public void conformalCentreXSlider_changed(ChangeEvent e) {
    flameSliderChanged(data.conformalCentreXSlider, data.conformalCentreXREd, "conformalCentreX", 100.0, false);
  }

  public void conformalCentreXREd_reset() {
    flameTextFieldReset(data.conformalCentreXSlider, data.conformalCentreXREd, "conformalCentreX", 100.0, false);
  }

  public void conformalCentreYREd_changed() {
    flameTextFieldChanged(data.conformalCentreYSlider, data.conformalCentreYREd, "conformalCentreY", 100.0, false);
  }

  public void conformalCentreYSlider_changed(ChangeEvent e) {
    flameSliderChanged(data.conformalCentreYSlider, data.conformalCentreYREd, "conformalCentreY", 100.0, false);
  }

  public void conformalCentreYREd_reset() {
    flameTextFieldReset(data.conformalCentreYSlider, data.conformalCentreYREd, "conformalCentreY", 100.0, false);
  }

  public void conformalScaleREd_changed() {
    flameTextFieldChanged(data.conformalScaleSlider, data.conformalScaleREd, "conformalScale", 100.0, false);
  }

  public void conformalScaleSlider_changed(ChangeEvent e) {
    flameSliderChanged(data.conformalScaleSlider, data.conformalScaleREd, "conformalScale", 100.0, false);
  }

  public void conformalScaleREd_reset() {
    flameTextFieldReset(data.conformalScaleSlider, data.conformalScaleREd, "conformalScale", 100.0, false);
  }

  public void conformalRotationREd_changed() {
    flameTextFieldChanged(data.conformalRotationSlider, data.conformalRotationREd, "conformalRotation", 1.0, false);
  }

  public void conformalRotationSlider_changed(ChangeEvent e) {
    flameSliderChanged(data.conformalRotationSlider, data.conformalRotationREd, "conformalRotation", 1.0, false);
  }

  public void conformalRotationREd_reset() {
    flameTextFieldReset(data.conformalRotationSlider, data.conformalRotationREd, "conformalRotation", 1.0, false);
  }

  public void conformalTwistREd_changed() {
    flameTextFieldChanged(data.conformalTwistSlider, data.conformalTwistREd, "conformalTwist", 1.0, false);
  }

  public void conformalTwistSlider_changed(ChangeEvent e) {
    flameSliderChanged(data.conformalTwistSlider, data.conformalTwistREd, "conformalTwist", 1.0, false);
  }

  public void conformalTwistREd_reset() {
    flameTextFieldReset(data.conformalTwistSlider, data.conformalTwistREd, "conformalTwist", 1.0, false);
  }

  public void conformalRatioREd_changed() {
    flameTextFieldChanged(data.conformalRatioSlider, data.conformalRatioREd, "conformalRatio", 100.0, false);
  }

  public void conformalRatioSlider_changed(ChangeEvent e) {
    flameSliderChanged(data.conformalRatioSlider, data.conformalRatioREd, "conformalRatio", 100.0, false);
  }

  public void conformalRatioREd_reset() {
    flameTextFieldReset(data.conformalRatioSlider, data.conformalRatioREd, "conformalRatio", 100.0, false);
  }

  public void conformalInnerRadiusREd_changed() {
    flameTextFieldChanged(data.conformalInnerRadiusSlider, data.conformalInnerRadiusREd, "conformalInnerRadius", 100.0, false);
  }

  public void conformalInnerRadiusSlider_changed(ChangeEvent e) {
    flameSliderChanged(data.conformalInnerRadiusSlider, data.conformalInnerRadiusREd, "conformalInnerRadius", 100.0, false);
  }

  public void conformalInnerRadiusREd_reset() {
    flameTextFieldReset(data.conformalInnerRadiusSlider, data.conformalInnerRadiusREd, "conformalInnerRadius", 100.0, false);
  }

  public void conformalZoomREd_changed() {
    flameTextFieldChanged(data.conformalZoomSlider, data.conformalZoomREd, "conformalZoom", 100.0, false);
  }

  public void conformalZoomSlider_changed(ChangeEvent e) {
    flameSliderChanged(data.conformalZoomSlider, data.conformalZoomREd, "conformalZoom", 100.0, false);
  }

  public void conformalZoomREd_reset() {
    flameTextFieldReset(data.conformalZoomSlider, data.conformalZoomREd, "conformalZoom", 100.0, false);
  }

  public void conformalPoleXREd_changed() {
    flameTextFieldChanged(data.conformalPoleXSlider, data.conformalPoleXREd, "conformalPoleX", 100.0, false);
  }

  public void conformalPoleXSlider_changed(ChangeEvent e) {
    flameSliderChanged(data.conformalPoleXSlider, data.conformalPoleXREd, "conformalPoleX", 100.0, false);
  }

  public void conformalPoleXREd_reset() {
    flameTextFieldReset(data.conformalPoleXSlider, data.conformalPoleXREd, "conformalPoleX", 100.0, false);
  }

  public void conformalPoleYREd_changed() {
    flameTextFieldChanged(data.conformalPoleYSlider, data.conformalPoleYREd, "conformalPoleY", 100.0, false);
  }

  public void conformalPoleYSlider_changed(ChangeEvent e) {
    flameSliderChanged(data.conformalPoleYSlider, data.conformalPoleYREd, "conformalPoleY", 100.0, false);
  }

  public void conformalPoleYREd_reset() {
    flameTextFieldReset(data.conformalPoleYSlider, data.conformalPoleYREd, "conformalPoleY", 100.0, false);
  }

  public void conformalTypeCmb_changed() {
    if (!isNoRefresh()) {
      Flame flame = getCurrFlame();
      if (flame != null && data.conformalTypeCmb.getSelectedItem() != null && data.conformalTypeCmb.getSelectedItem() != flame.getConformalType()) {
        owner.saveUndoPoint();
        ConformalMapType type = (ConformalMapType) data.conformalTypeCmb.getSelectedItem();
        flame.setConformalType(type);
        // even brightness is cheap for Droste, but throws away most points of the maps that span many scales
        flame.setConformalEven(type == ConformalMapType.DROSTE);
        setNoRefresh(true);
        try {
          data.conformalEvenCBx.setSelected(flame.isConformalEven());
        }
        finally {
          setNoRefresh(false);
        }
        enableConformalUI();
        owner.refreshFlameImage(true, false, 1, true, false);
      }
    }
  }

  public void conformalTypeCmb_reset() {
    data.conformalTypeCmb.setSelectedItem(ConformalMapType.NONE);
    conformalTypeCmb_changed();
  }

  public void conformalCutCBx_changed() {
    if (!isNoRefresh()) {
      Flame flame = getCurrFlame();
      if (flame != null && flame.isConformalCut() != data.conformalCutCBx.isSelected()) {
        owner.saveUndoPoint();
        flame.setConformalCut(data.conformalCutCBx.isSelected());
        owner.refreshFlameImage(true, false, 1, true, false);
      }
    }
  }

  public void conformalEvenCBx_changed() {
    if (!isNoRefresh()) {
      Flame flame = getCurrFlame();
      if (flame != null && flame.isConformalEven() != data.conformalEvenCBx.isSelected()) {
        owner.saveUndoPoint();
        flame.setConformalEven(data.conformalEvenCBx.isSelected());
        owner.refreshFlameImage(true, false, 1, true, false);
      }
    }
  }

  public void enableConformalUI() {
    if (data.conformalTypeCmb == null) {
      return;
    }
    boolean enabled = getCurrFlame() != null;
    ConformalMapType type = enabled ? getCurrFlame().getConformalType() : null;
    boolean on = type != null && type != ConformalMapType.NONE;
    boolean droste = type == ConformalMapType.DROSTE;
    boolean mobius = type == ConformalMapType.MOBIUS;
    data.conformalTypeCmb.setEnabled(enabled);
    data.conformalCutCBx.setEnabled(droste);
    data.conformalEvenCBx.setEnabled(on);
    enableControl(data.conformalCentreXREd, !on);
    enableControl(data.conformalCentreYREd, !on);
    enableControl(data.conformalScaleREd, !on);
    enableControl(data.conformalRotationREd, !on);
    enableControl(data.conformalTwistREd, !droste);
    enableControl(data.conformalRatioREd, !droste);
    enableControl(data.conformalInnerRadiusREd, !droste);
    enableControl(data.conformalZoomREd, !droste);
    enableControl(data.conformalPoleXREd, !mobius);
    enableControl(data.conformalPoleYREd, !mobius);
  }

  public void contourModeCmb_changed() {
    if (!isNoRefresh()) {
      Flame flame = getCurrFlame();
      if (flame != null && data.contourModeCmb.getSelectedItem() != null && data.contourModeCmb.getSelectedItem() != flame.getContourMode()) {
        owner.saveUndoPoint();
        flame.setContourMode((ContourMode) data.contourModeCmb.getSelectedItem());
        enableContourUI();
        owner.refreshFlameImage(true, false, 1, true, false);
      }
    }
  }

  public void contourModeCmb_reset() {
    data.contourModeCmb.setSelectedItem(ContourMode.OFF);
    contourModeCmb_changed();
  }

  public void contourLineColorCmb_changed() {
    if (!isNoRefresh()) {
      Flame flame = getCurrFlame();
      if (flame != null && data.contourLineColorCmb.getSelectedItem() != null && data.contourLineColorCmb.getSelectedItem() != flame.getContourLineColor()) {
        owner.saveUndoPoint();
        flame.setContourLineColor((ContourLineColor) data.contourLineColorCmb.getSelectedItem());
        owner.refreshFlameImage(true, false, 1, true, false);
      }
    }
  }

  public void contourLineColorCmb_reset() {
    data.contourLineColorCmb.setSelectedItem(ContourLineColor.GRADIENT);
    contourLineColorCmb_changed();
  }

  public void contourPaperCBx_changed() {
    if (!isNoRefresh()) {
      Flame flame = getCurrFlame();
      if (flame != null && flame.isContourPaper() != data.contourPaperCBx.isSelected()) {
        owner.saveUndoPoint();
        flame.setContourPaper(data.contourPaperCBx.isSelected());
        owner.refreshFlameImage(true, false, 1, true, false);
      }
    }
  }

  public void enableContourUI() {
    if (data.contourModeCmb == null) {
      return;
    }
    boolean enabled = getCurrFlame() != null;
    boolean on = enabled && getCurrFlame().getContourMode() != null && getCurrFlame().getContourMode() != ContourMode.OFF;
    data.contourModeCmb.setEnabled(enabled);
    data.contourLineColorCmb.setEnabled(on);
    data.contourPaperCBx.setEnabled(on && getCurrFlame().getContourMode() == ContourMode.LINES);
    enableControl(data.contourLevelsREd, !on);
    enableControl(data.contourSoftnessREd, !on);
    enableControl(data.contourThresholdREd, !on);
    enableControl(data.contourLineWidthREd, !on);
  }

  public void trailModeCmb_changed() {
    if (!isNoRefresh()) {
      Flame flame = getCurrFlame();
      if (flame != null && data.trailModeCmb.getSelectedItem() != null) {
        owner.saveUndoPoint();
        TrailMode newMode = (TrailMode) data.trailModeCmb.getSelectedItem();
        if (newMode != flame.getTrailMode()) {
          // the two mode settings mean something else in every mode: start from that mode's defaults
          flame.setTrailParam1(newMode.getParam1Default());
          flame.setTrailParam2(newMode.getParam2Default());
        }
        flame.setTrailMode(newMode);
        boolean oldNoRefresh = isNoRefresh();
        setNoRefresh(true);
        try {
          refreshTrailParams();
        }
        finally {
          setNoRefresh(oldNoRefresh);
        }
        enableTrailUI();
        owner.refreshFlameImage(true, false, 1, true, false);
      }
    }
  }

  public void trailModeCmb_reset() {
    data.trailModeCmb.setSelectedItem(TrailMode.OFF);
    trailModeCmb_changed();
  }

  public void trailPointsCBx_changed() {
    if (!isNoRefresh()) {
      Flame flame = getCurrFlame();
      if (flame != null && flame.isTrailPoints() != data.trailPointsCBx.isSelected()) {
        owner.saveUndoPoint();
        flame.setTrailPoints(data.trailPointsCBx.isSelected());
        owner.refreshFlameImage(true, false, 1, true, false);
      }
    }
  }

  public void enableTrailUI() {
    if (data.trailModeCmb == null) {
      return;
    }
    boolean enabled = getCurrFlame() != null;
    boolean on = enabled && getCurrFlame().getTrailMode() != null && getCurrFlame().getTrailMode() != TrailMode.OFF;
    data.trailModeCmb.setEnabled(enabled);
    data.trailPointsCBx.setEnabled(on);
    enableControl(data.trailSamplesREd, !on);
    enableControl(data.trailMaxLengthREd, !on);
    enableControl(data.trailTailREd, !on);
    enableControl(data.trailFadeREd, !on);
    TrailMode mode = on ? getCurrFlame().getTrailMode() : TrailMode.OFF;
    if (data.trailParam1REd != null) {
      enableControl(data.trailParam1REd, !on || mode.getParam1Name().length() == 0);
      enableControl(data.trailParam2REd, !on || mode.getParam2Name().length() == 0);
      data.trailParam1Lbl.setEnabled(on && mode.getParam1Name().length() > 0);
      data.trailParam2Lbl.setEnabled(on && mode.getParam2Name().length() > 0);
    }
  }

  public void postSymmetryOrderREd_changed() {
    flameTextFieldChanged(data.postSymmetryOrderSlider, data.postSymmetryOrderREd, "postSymmetryOrder", 1.0, false);
  }

  public void postSymmetryOrderSlider_changed(ChangeEvent e) {
    flameSliderChanged(data.postSymmetryOrderSlider, data.postSymmetryOrderREd, "postSymmetryOrder", 1.0, false);
  }

  public void stereo3dModeCmb_changed() {
    if (!isNoRefresh()) {
      Flame flame = getCurrFlame();
      if (flame != null) {
        owner.saveUndoPoint();
        flame.setStereo3dMode((Stereo3dMode) data.stereo3dModeCmb.getSelectedItem());
        enableStereo3dUI();
        owner.refreshFlameImage(true, false, 1, true, false);
      }
    }
  }

  public void stereo3dLeftEyeColorCmb_changed() {
    if (!isNoRefresh()) {
      Flame flame = getCurrFlame();
      if (flame != null) {
        owner.saveUndoPoint();
        flame.setStereo3dLeftEyeColor((Stereo3dColor) data.stereo3dLeftEyeColorCmb.getSelectedItem());
        owner.refreshFlameImage(true, false, 1, true, false);
      }
    }
  }

  public void stereo3dRightEyeColorCmb_changed() {
    if (!isNoRefresh()) {
      Flame flame = getCurrFlame();
      if (flame != null) {
        owner.saveUndoPoint();
        flame.setStereo3dRightEyeColor((Stereo3dColor) data.stereo3dRightEyeColorCmb.getSelectedItem());
        owner.refreshFlameImage(true, false, 1, true, false);
      }
    }
  }

  public void stereo3dAngleREd_changed() {
    flameTextFieldChanged(data.stereo3dAngleSlider, data.stereo3dAngleREd, "stereo3dAngle", TinaController.SLIDER_SCALE_GAMMA_THRESHOLD, false);
  }

  public void stereo3dAngleSlider_changed(ChangeEvent e) {
    flameSliderChanged(data.stereo3dAngleSlider, data.stereo3dAngleREd, "stereo3dAngle", TinaController.SLIDER_SCALE_GAMMA_THRESHOLD, false);
  }

  public void stereo3dEyeDistREd_changed() {
    flameTextFieldChanged(data.stereo3dEyeDistSlider, data.stereo3dEyeDistREd, "stereo3dEyeDist", TinaController.SLIDER_SCALE_GAMMA_THRESHOLD, false);
  }

  public void stereo3dEyeDistSlider_changed(ChangeEvent e) {
    flameSliderChanged(data.stereo3dEyeDistSlider, data.stereo3dEyeDistREd, "stereo3dEyeDist", TinaController.SLIDER_SCALE_GAMMA_THRESHOLD, false);
  }

  public void stereo3dFocalOffsetREd_changed() {
    flameTextFieldChanged(data.stereo3dFocalOffsetSlider, data.stereo3dFocalOffsetREd, "stereo3dFocalOffset", TinaController.SLIDER_SCALE_GAMMA_THRESHOLD, false);
  }

  public void stereo3dFocalOffsetSlider_changed(ChangeEvent e) {
    flameSliderChanged(data.stereo3dFocalOffsetSlider, data.stereo3dFocalOffsetREd, "stereo3dFocalOffset", TinaController.SLIDER_SCALE_GAMMA_THRESHOLD, false);
  }

  public void stereo3dInterpolatedImageCountREd_changed() {
    flameTextFieldChanged(data.stereo3dInterpolatedImageCountSlider, data.stereo3dInterpolatedImageCountREd, "stereo3dInterpolatedImageCount", 1.0, false);
  }

  public void stereo3dInterpolatedImageCountSlider_changed(ChangeEvent e) {
    flameSliderChanged(data.stereo3dInterpolatedImageCountSlider, data.stereo3dInterpolatedImageCountREd, "stereo3dInterpolatedImageCount", 1.0, false);
  }

  public void stereo3dPreviewCmb_changed() {
    if (!isNoRefresh()) {
      Flame flame = getCurrFlame();
      if (flame != null) {
        owner.saveUndoPoint();
        flame.setStereo3dPreview((Stereo3dPreview) data.stereo3dPreviewCmb.getSelectedItem());
        enableStereo3dUI();
        owner.refreshFlameImage(true, false, 1, true, false);
      }
    }
  }

  public void stereo3dSwapSidesCBx_changed() {
    Flame flame = getCurrFlame();
    if (flame != null) {
      boolean swap = data.stereo3dSwapSidesCBx.isSelected();
      if (swap != flame.isStereo3dSwapSides()) {
        owner.saveUndoPoint();
        flame.setStereo3dSwapSides(swap);
        owner.refreshFlameImage(true, false, 1, true, false);
      }
    }
  }

  public void camPosXSlider_stateChanged(ChangeEvent e, boolean pMouseDown) {
    flameSliderChanged(data.camPosXSlider, data.camPosXREd, "camPosX", TinaController.SLIDER_SCALE_CENTRE, false, pMouseDown);
  }

  public void camPosYSlider_stateChanged(ChangeEvent e, boolean pMouseDown) {
    flameSliderChanged(data.camPosYSlider, data.camPosYREd, "camPosY", TinaController.SLIDER_SCALE_CENTRE, false, pMouseDown);
  }

  public void camPosZSlider_stateChanged(ChangeEvent e, boolean pMouseDown) {
    flameSliderChanged(data.camPosZSlider, data.camPosZREd, "camPosZ", TinaController.SLIDER_SCALE_CENTRE, false, pMouseDown);
  }

  public void camPosXREd_changed(boolean pMouseDown) {
    flameTextFieldChanged(data.camPosXSlider, data.camPosXREd, "camPosX", TinaController.SLIDER_SCALE_CENTRE, false, pMouseDown);
  }

  public void camPosYREd_changed(boolean pMouseDown) {
    flameTextFieldChanged(data.camPosYSlider, data.camPosYREd, "camPosY", TinaController.SLIDER_SCALE_CENTRE, false, pMouseDown);
  }

  public void camPosZREd_changed(boolean pMouseDown) {
    flameTextFieldChanged(data.camPosZSlider, data.camPosZREd, "camPosZ", TinaController.SLIDER_SCALE_CENTRE, false, pMouseDown);
  }

  public void dofDOFShapeCmb_changed() {
    if (!isNoRefresh()) {
      Flame flame = getCurrFlame();
      if (flame != null) {
        owner.saveUndoPoint();
        DOFBlurShapeType shape = (DOFBlurShapeType) data.dofDOFShapeCmb.getSelectedItem();
        flame.setCamDOFShape(shape);
        shape.getDOFBlurShape().setDefaultParams(getCurrFlame());
        setupDOFParamsControls(getCurrFlame().getCamDOFShape());
        refreshBokehParams();
        owner.refreshFlameImage(true, false, 1, true, false);
      }
    }
  }

  public void dofDOFScaleSlider_stateChanged(ChangeEvent e) {
    flameSliderChanged(data.dofDOFScaleSlider, data.dofDOFScaleREd, "camDOFScale", TinaController.SLIDER_SCALE_ZOOM, false);
  }

  public void dofDOFScaleREd_changed() {
    flameTextFieldChanged(data.dofDOFScaleSlider, data.dofDOFScaleREd, "camDOFScale", TinaController.SLIDER_SCALE_ZOOM, false);
  }

  public void dofDOFAngleSlider_stateChanged(ChangeEvent e) {
    flameSliderChanged(data.dofDOFAngleSlider, data.dofDOFAngleREd, "camDOFAngle", TinaController.SLIDER_SCALE_ZOOM, false);
  }

  public void dofDOFAngleREd_changed() {
    flameTextFieldChanged(data.dofDOFAngleSlider, data.dofDOFAngleREd, "camDOFAngle", TinaController.SLIDER_SCALE_ZOOM, false);
  }

  public void dofDOFFadeSlider_stateChanged(ChangeEvent e) {
    flameSliderChanged(data.dofDOFFadeSlider, data.dofDOFFadeREd, "camDOFFade", TinaController.SLIDER_SCALE_ZOOM, false);
  }

  public void dofDOFFadeREd_changed() {
    flameTextFieldChanged(data.dofDOFFadeSlider, data.dofDOFFadeREd, "camDOFFade", TinaController.SLIDER_SCALE_ZOOM, false);
  }

  public void dofDOFParam1Slider_stateChanged(ChangeEvent e) {
    flameSliderChanged(data.dofDOFParam1Slider, data.dofDOFParam1REd, "camDOFParam1", TinaController.SLIDER_SCALE_ZOOM, false);
  }

  public void dofDOFParam1REd_changed() {
    flameTextFieldChanged(data.dofDOFParam1Slider, data.dofDOFParam1REd, "camDOFParam1", TinaController.SLIDER_SCALE_ZOOM, false);
  }

  public void dofDOFParam2Slider_stateChanged(ChangeEvent e) {
    flameSliderChanged(data.dofDOFParam2Slider, data.dofDOFParam2REd, "camDOFParam2", TinaController.SLIDER_SCALE_ZOOM, false);
  }

  public void dofDOFParam2REd_changed() {
    flameTextFieldChanged(data.dofDOFParam2Slider, data.dofDOFParam2REd, "camDOFParam2", TinaController.SLIDER_SCALE_ZOOM, false);
  }

  public void dofDOFParam3Slider_stateChanged(ChangeEvent e) {
    flameSliderChanged(data.dofDOFParam3Slider, data.dofDOFParam3REd, "camDOFParam3", TinaController.SLIDER_SCALE_ZOOM, false);
  }

  public void dofDOFParam3REd_changed() {
    flameTextFieldChanged(data.dofDOFParam3Slider, data.dofDOFParam3REd, "camDOFParam3", TinaController.SLIDER_SCALE_ZOOM, false);
  }

  public void dofDOFParam4Slider_stateChanged(ChangeEvent e) {
    flameSliderChanged(data.dofDOFParam4Slider, data.dofDOFParam4REd, "camDOFParam4", TinaController.SLIDER_SCALE_ZOOM, false);
  }

  public void dofDOFParam4REd_changed() {
    flameTextFieldChanged(data.dofDOFParam4Slider, data.dofDOFParam4REd, "camDOFParam4", TinaController.SLIDER_SCALE_ZOOM, false);
  }

  public void dofDOFParam5Slider_stateChanged(ChangeEvent e) {
    flameSliderChanged(data.dofDOFParam5Slider, data.dofDOFParam5REd, "camDOFParam5", TinaController.SLIDER_SCALE_ZOOM, false);
  }

  public void dofDOFParam5REd_changed() {
    flameTextFieldChanged(data.dofDOFParam5Slider, data.dofDOFParam5REd, "camDOFParam5", TinaController.SLIDER_SCALE_ZOOM, false);
  }

  public void dofDOFParam6Slider_stateChanged(ChangeEvent e) {
    flameSliderChanged(data.dofDOFParam6Slider, data.dofDOFParam6REd, "camDOFParam6", TinaController.SLIDER_SCALE_ZOOM, false);
  }

  public void dofDOFParam6REd_changed() {
    flameTextFieldChanged(data.dofDOFParam6Slider, data.dofDOFParam6REd, "camDOFParam6", TinaController.SLIDER_SCALE_ZOOM, false);
  }

  public void spatialOversamplingSlider_stateChanged(ChangeEvent e) {
    flameSliderChanged(data.tinaSpatialOversamplingSlider, data.tinaSpatialOversamplingREd, "spatialOversampling", 1.0, false);
    owner.refreshFilterKernelPreviewImg();
  }

  public void spatialOversamplingREd_changed() {
    flameTextFieldChanged(data.tinaSpatialOversamplingSlider, data.tinaSpatialOversamplingREd, "spatialOversampling", 1.0, false);
    owner.refreshFilterKernelPreviewImg();
  }

  public void flameTransparencyCbx_changed() {
    if (!isNoRefresh()) {
      Flame flame = getCurrFlame();
      if (flame != null) {
        owner.saveUndoPoint();
        flame.setBGTransparency(data.bgTransparencyCBx.isSelected());
        enableControls();
      }
    }
  }

  public void filterIndicatorCheckBox_changed() {
    if (!isNoRefresh()) {
      Flame flame = getCurrFlame();
      if (flame != null) {
        owner.saveUndoPoint();
        flame.setSpatialFilterIndicator(data.tinaFilterIndicatorCBx.isSelected());
        owner.refreshFlameImage(true, false, 1, true, true);
      }
    }
  }

  public void tinaOptiXDenoiserBlendSlider_stateChanged(ChangeEvent e) {
    flameSliderChanged(data.tinaOptiXDenoiserBlendSlider, data.tinaOptiXDenoiserBlendField, "postOptiXDenoiserBlend", TinaController.SLIDER_SCALE_POST_OPTIX_DENOISER_BLEND, true);
  }

  public void tinaOptiXDenoiserBlendField_changed() {
    flameTextFieldChanged(data.tinaOptiXDenoiserBlendSlider, data.tinaOptiXDenoiserBlendField, "postOptiXDenoiserBlend", TinaController.SLIDER_SCALE_POST_OPTIX_DENOISER_BLEND, true);
  }

  public void foregroundOpacitySlider_stateChanged(ChangeEvent e, boolean pMouseDown) {
    flameSliderChanged(data.foregroundOpacitySlider, data.foregroundOpacityField, "foregroundOpacity", TinaController.SLIDER_SCALE_POST_NOISE_FILTER_THRESHOLD, true, pMouseDown);
  }

  public void foregroundOpacityREd_changed(boolean pMouseDown) {
    flameTextFieldChanged(data.foregroundOpacitySlider, data.foregroundOpacityField, "foregroundOpacity", TinaController.SLIDER_SCALE_POST_NOISE_FILTER_THRESHOLD, true, pMouseDown);
  }

  public void postBlurRadiusREd_changed() {
    flameTextFieldChanged(data.postBlurRadiusSlider, data.postBlurRadiusREd, "postBlurRadius", 1.0, false);
  }

  public void postBlurRadiusSlider_changed() {
    flameSliderChanged(data.postBlurRadiusSlider, data.postBlurRadiusREd, "postBlurRadius", 1.0, false);
  }

  public void zBufferScaleREd_changed() {
    flameTextFieldChanged(data.tinaZBufferScaleSlider, data.tinaZBufferScaleREd, "zBufferScale", TinaController.SLIDER_SCALE_CENTRE, true);
  }

  public void zBufferScaleSlider_changed() {
    flameSliderChanged(data.tinaZBufferScaleSlider, data.tinaZBufferScaleREd, "zBufferScale", TinaController.SLIDER_SCALE_CENTRE, false);
  }

  public void zBufferBiasREd_changed() {
    flameTextFieldChanged(data.tinaZBufferBiasSlider, data.tinaZBufferBiasREd, "zBufferBias", TinaController.SLIDER_SCALE_CENTRE, true);
  }

  public void zBufferBiasSlider_changed() {
    flameSliderChanged(data.tinaZBufferBiasSlider, data.tinaZBufferBiasREd, "zBufferBias", TinaController.SLIDER_SCALE_CENTRE, false);
  }

  public void zBufferShiftREd_changed() {
    flameTextFieldChanged(data.tinaZBufferShiftSlider, data.tinaZBufferShiftREd, "zBufferShift", TinaController.SLIDER_SCALE_CENTRE, true);
  }

  public void zBufferShiftSlider_changed() {
    flameSliderChanged(data.tinaZBufferShiftSlider, data.tinaZBufferShiftREd, "zBufferShift", TinaController.SLIDER_SCALE_CENTRE, false);
  }

  public ZBufferFilename getZBufferFilenameSetting() {
    if (data.tinaZBufferFilename1.isSelected())
      return ZBufferFilename.PRE_ZBUF;
    else if (data.tinaZBufferFilename2.isSelected())
      return ZBufferFilename.POST_DEPTH;
    else
      return ZBufferFilename.PRE_ZBUF;
  }

  public void zBufferFilename_changed() {
    getCurrFlame().setZBufferFilename(getZBufferFilenameSetting());
  }

  public void postBlurFadeREd_changed() {
    flameTextFieldChanged(data.postBlurFadeSlider, data.postBlurFadeREd, "postBlurFade", TinaController.SLIDER_SCALE_AMBIENT, false);
  }

  public void postBlurFadeSlider_changed() {
    flameSliderChanged(data.postBlurFadeSlider, data.postBlurFadeREd, "postBlurFade", TinaController.SLIDER_SCALE_AMBIENT, false);
  }

  public void postBlurFallOffSlider_changed() {
    flameSliderChanged(data.postBlurFallOffSlider, data.postBlurFallOffREd, "postBlurFallOff", TinaController.SLIDER_SCALE_AMBIENT, false);
  }

  public void postBlurFallOffREd_changed() {
    flameTextFieldChanged(data.postBlurFallOffSlider, data.postBlurFallOffREd, "postBlurFallOff", TinaController.SLIDER_SCALE_AMBIENT, false);
  }

  public void solidRenderingCBx_changed() {
    if (!isNoRefresh()) {
      Flame flame = getCurrFlame();
      if (flame != null) {
        owner.saveUndoPoint();
        flame.getSolidRenderSettings().setSolidRenderingEnabled(data.solidRenderingToggleBtn.isSelected());
        if (data.solidRenderingToggleBtn.isSelected()) {
          flame.setDefaultSolidRenderingSettings();
          refreshFlameValues();
        }
        enableControls();
        owner.refreshFlameImage(true, false, 1, true, false);
      }
    }
  }

  public void solidRenderingEnableAOCBx_changed() {
    if (!isNoRefresh()) {
      Flame flame = getCurrFlame();
      if (flame != null) {
        owner.saveUndoPoint();
        flame.getSolidRenderSettings().setAoEnabled(data.tinaSolidRenderingEnableAOCBx.isSelected());
        enableControls();
        owner.refreshFlameImage(true, false, 1, true, false);
      }
    }
  }

  public void randomizeLightPosition() {
    if (!isNoRefresh()) {
      DistantLight light = getSolidRenderingSelectedLight();
      if (light != null) {
        owner.saveUndoPoint();
        light.setCastShadows(data.tinaSolidRenderingLightCastShadowsCBx.isSelected());
        light.setAltitude((0.5 - Math.random()) * 60.0);
        light.setAzimuth((0.5 - Math.random()) * 40.0);
        refreshLightPosControls(light);
        owner.refreshFlameImage(true, false, 1, true, !areShadowsEnabled());
      }
    }
  }

  public void solidRenderingLightCastShadowsCBx_changed() {
    if (!isNoRefresh()) {
      DistantLight light = getSolidRenderingSelectedLight();
      if (light != null) {
        owner.saveUndoPoint();
        light.setCastShadows(data.tinaSolidRenderingLightCastShadowsCBx.isSelected());
        enableControls();
        owner.refreshFlameImage(true, false, 1, true, true);
      }
    }
  }

  public void solidRenderingMaterialSpecularColorBtn_clicked() {
    MaterialSettings material = getSolidRenderingSelectedMaterial();
    if (material != null) {
      owner.undoManager.saveUndoPoint(getCurrFlame());

      ResourceManager rm = ResourceManager.all(FilePropertyEditor.class);
      String title = rm.getString("ColorPropertyEditor.title");

      Color selectedColor = JColorChooser.showDialog(rootPanel, title, new Color(Tools.roundColor(material.getPhongRed() * GammaCorrectionFilter.COLORSCL), Tools.roundColor(material.getPhongGreen() * GammaCorrectionFilter.COLORSCL), Tools.roundColor(material.getPhongBlue() * GammaCorrectionFilter.COLORSCL)));
      if (selectedColor != null) {
        material.setPhongRed((double) selectedColor.getRed() / GammaCorrectionFilter.COLORSCL);
        material.setPhongGreen((double) selectedColor.getGreen() / GammaCorrectionFilter.COLORSCL);
        material.setPhongBlue((double) selectedColor.getBlue() / GammaCorrectionFilter.COLORSCL);
        owner.refreshFlameImage(true, false, 1, true, true);
        refreshSolidRenderMaterialSpecularColorIndicator();
      }
    }
  }

  public void solidRenderingMaterialSpecularColorBtn_reset() {
    MaterialSettings material = getSolidRenderingSelectedMaterial();
    if (material != null) {
      owner.undoManager.saveUndoPoint(getCurrFlame());
      MaterialSettings newMaterial = new Flame().getSolidRenderSettings().getMaterials().get(0);
      material.setPhongRed(newMaterial.getPhongRed());
      material.setPhongGreen(newMaterial.getPhongGreen());
      material.setPhongBlue(newMaterial.getPhongBlue());
      owner.refreshFlameImage(true, false, 1, true, true);
      refreshSolidRenderMaterialSpecularColorIndicator();
    }
  }

  public void randomizeLightColor() {
    DistantLight light = getSolidRenderingSelectedLight();
    if (light != null) {
      owner.undoManager.saveUndoPoint(getCurrFlame());
      List<RGBColor> rndColors = new AllRandomGradientGenerator().generateKeyFrames(7);
      RGBColor rndColor = rndColors.get((int) (Math.random() * rndColors.size()));
      Color selectedColor = new Color(rndColor.getRed(), rndColor.getGreen(), rndColor.getBlue());
      setLightColor(light, selectedColor);
    }
  }

  public void solidRenderingLightColorBtn_clicked() {
    DistantLight light = getSolidRenderingSelectedLight();
    if (light != null) {
      owner.undoManager.saveUndoPoint(getCurrFlame());

      ResourceManager rm = ResourceManager.all(FilePropertyEditor.class);
      String title = rm.getString("ColorPropertyEditor.title");

      Color selectedColor = JColorChooser.showDialog(rootPanel, title, new Color(Tools.roundColor(light.getRed() * GammaCorrectionFilter.COLORSCL), Tools.roundColor(light.getGreen() * GammaCorrectionFilter.COLORSCL), Tools.roundColor(light.getBlue() * GammaCorrectionFilter.COLORSCL)));
      setLightColor(light, selectedColor);
    }
  }

  private void setLightColor(DistantLight light, Color selectedColor) {
    if (selectedColor != null) {
      light.setRed((double) selectedColor.getRed() / GammaCorrectionFilter.COLORSCL);
      light.setGreen((double) selectedColor.getGreen() / GammaCorrectionFilter.COLORSCL);
      light.setBlue((double) selectedColor.getBlue() / GammaCorrectionFilter.COLORSCL);
      owner.refreshFlameImage(true, false, 1, true, true);
      refreshSolidRenderLightColorIndicator();
    }
  }

  public void solidRenderingSelectedMaterialCmb_changed() {
    refreshSolidRenderingMaterialControls();
  }

  public void solidRenderingSelectedLightCmb_changed() {
    refreshSolidRenderingLightControls();
  }

  public void solidRenderingAddLightBtn_clicked() {
    getCurrFlame().getSolidRenderSettings().addLight();
    setNoRefresh(true);
    try {
      refreshSolidRenderingSelectedLightCmb();
      data.tinaSolidRenderingSelectedLightCmb.setSelectedIndex(getCurrFlame().getSolidRenderSettings().getLights().size() - 1);
    }
    finally {
      setNoRefresh(false);
    }
    refreshSolidRenderingLightControls();
    enableSolidRenderUI();
    owner.refreshFlameImage(true, false, 1, true, true);
  }

  public void solidRenderingDeleteLightBtn_clicked() {
    getCurrFlame().getSolidRenderSettings().getLights().remove(data.tinaSolidRenderingSelectedLightCmb.getSelectedIndex());
    setNoRefresh(true);
    try {
      refreshSolidRenderingSelectedLightCmb();
      if (getCurrFlame().getSolidRenderSettings().getLights().size() > 0) {
        data.tinaSolidRenderingSelectedLightCmb.setSelectedIndex(0);
      }
    }
    finally {
      setNoRefresh(false);
    }
    refreshSolidRenderingLightControls();
    enableSolidRenderUI();
    owner.refreshFlameImage(true, false, 1, true, true);
  }

  public void solidRenderingResetLightsBtn_clicked() {
    setNoRefresh(true);
    try {
      getCurrFlame().getSolidRenderSettings().setupDefaultLights();
      refreshSolidRenderingSelectedLightCmb();
      data.tinaSolidRenderingSelectedLightCmb.setSelectedIndex(0);
    }
    finally {
      setNoRefresh(false);
    }
    refreshSolidRenderingLightControls();
    enableSolidRenderUI();
    owner.refreshFlameImage(true, false, 1, true, true);
  }

  public void solidRenderingResetHardShadowsBtn_clicked() {
    setNoRefresh(true);
    try {
      getCurrFlame().getSolidRenderSettings().setupDefaultHardShadowOptions();
    }
    finally {
      setNoRefresh(false);
    }
    refreshSolidRenderingGlobals();
    enableSolidRenderUI();
    owner.refreshFlameImage(true, false, 1, true, true);
  }

  public void solidRenderingResetAmbientShadowsBtn_clicked() {
    setNoRefresh(true);
    try {
      getCurrFlame().getSolidRenderSettings().setupDefaultAmbientShadowOptions();
    }
    finally {
      setNoRefresh(false);
    }
    refreshSolidRenderingGlobals();
    enableSolidRenderUI();
    owner.refreshFlameImage(true, false, 1, true, true);
  }

  public void solidRenderingAddMaterialBtn_clicked() {
    getCurrFlame().getSolidRenderSettings().addMaterial();
    setNoRefresh(true);
    try {
      refreshSolidRenderingSelectedMaterialCmb();
      data.tinaSolidRenderingSelectedMaterialCmb.setSelectedIndex(getCurrFlame().getSolidRenderSettings().getMaterials().size() - 1);
    }
    finally {
      setNoRefresh(false);
    }
    refreshSolidRenderingMaterialControls();
    enableSolidRenderUI();
    owner.refreshFlameImage(true, false, 1, true, true);
  }

  public void solidRenderingDeleteMaterialBtn_clicked() {
    getCurrFlame().getSolidRenderSettings().getMaterials().remove(data.tinaSolidRenderingSelectedMaterialCmb.getSelectedIndex());
    setNoRefresh(true);
    try {
      refreshSolidRenderingSelectedMaterialCmb();
      if (getCurrFlame().getSolidRenderSettings().getMaterials().size() > 0) {
        data.tinaSolidRenderingSelectedMaterialCmb.setSelectedIndex(0);
      }
    }
    finally {
      setNoRefresh(false);
    }
    refreshSolidRenderingMaterialControls();
    enableSolidRenderUI();
    owner.refreshFlameImage(true, false, 1, true, true);
  }

  public void solidRenderingResetMaterialsBtn_clicked() {
    setNoRefresh(true);
    try {
      getCurrFlame().getSolidRenderSettings().setupDefaultMaterials();
      refreshSolidRenderingSelectedMaterialCmb();
      data.tinaSolidRenderingSelectedMaterialCmb.setSelectedIndex(0);
    }
    finally {
      setNoRefresh(false);
    }
    refreshSolidRenderingMaterialControls();
    enableSolidRenderUI();
    owner.refreshFlameImage(true, false, 1, true, true);
  }

  public void solidRenderingMaterialDiffuseResponseCmb_changed() {
    if (!isNoRefresh()) {
      MaterialSettings material = getSolidRenderingSelectedMaterial();
      if (material != null) {
        owner.saveUndoPoint();
        material.setLightDiffFunc((LightDiffFunc) data.tinaSolidRenderingMaterialDiffuseResponseCmb.getSelectedItem());
        owner.refreshFlameImage(true, false, 1, true, true);
      }
    }
  }

  public void solidRenderingMaterialDiffuseResponseCmb_reset() {
    if (!isNoRefresh()) {
      data.tinaSolidRenderingMaterialDiffuseResponseCmb.setSelectedItem(new Flame().getSolidRenderSettings().getMaterials().get(0).getLightDiffFunc());
      solidRenderingMaterialDiffuseResponseCmb_changed();
    }
  }

  public void solidRenderingMaterialReflectionMappingCmb_changed() {
    if (!isNoRefresh()) {
      MaterialSettings material = getSolidRenderingSelectedMaterial();
      if (material != null) {
        owner.saveUndoPoint();
        material.setReflectionMapping((ReflectionMapping) data.tinaSolidRenderingMaterialReflectionMappingCmb.getSelectedItem());
        owner.refreshFlameImage(true, false, 1, true, true);
      }
    }
  }

  public void solidRenderingMaterialReflectionMappingCmb_reset() {
    if (!isNoRefresh()) {
      data.tinaSolidRenderingMaterialReflectionMappingCmb.setSelectedItem(new Flame().getSolidRenderSettings().getMaterials().get(0).getReflectionMapping());
      solidRenderingMaterialReflectionMappingCmb_changed();
    }
  }

  private void solidRenderingTextFieldChanged(JSlider pSlider, JWFNumberField pTextField, String pProperty, double pSliderScale, boolean pAllowUseCache) {
    if (isNoRefresh() || getCurrFlame() == null)
      return;
    setNoRefresh(true);
    try {
      owner.getFrameControlsUtil().valueChangedByTextField(getCurrFlame().getSolidRenderSettings(), pSlider, pTextField, pProperty, pSliderScale, 0.0);
      owner.refreshFlameImage(true, false, 1, true, pAllowUseCache);
    }
    finally {
      setNoRefresh(false);
    }
  }

  private void solidRenderingTextFieldReset(JSlider pSlider, JWFNumberField pTextField, String pProperty, double pSliderScale, boolean pAllowUseCache) {
    if (isNoRefresh() || getCurrFlame() == null)
      return;
    setNoRefresh(true);
    try {
      pTextField.setValue(owner.getFrameControlsUtil().getRawPropertyValue(new Flame().getSolidRenderSettings(), pProperty));
      owner.getFrameControlsUtil().valueChangedByTextField(getCurrFlame().getSolidRenderSettings(), pSlider, pTextField, pProperty, pSliderScale, 0.0);
      owner.refreshFlameImage(true, false, 1, true, pAllowUseCache);
    }
    finally {
      setNoRefresh(false);
    }
  }

  private void solidRenderingSliderChanged(JSlider pSlider, JWFNumberField pTextField, String pProperty, double pSliderScale, boolean pAllowUseCache) {
    if (isNoRefresh() || getCurrFlame() == null)
      return;
    setNoRefresh(true);
    try {
      owner.getFrameControlsUtil().valueChangedBySlider(getCurrFlame().getSolidRenderSettings(), pSlider, pTextField, pProperty, pSliderScale);
      owner.refreshFlameImage(true, false, 1, true, pAllowUseCache);
    }
    finally {
      setNoRefresh(false);
    }
  }

  private void solidRenderingMaterialTextFieldChanged(JSlider pSlider, JWFNumberField pTextField, String pProperty, double pSliderScale, boolean pAllowUseCache) {
    if (isNoRefresh() || getCurrFlame() == null)
      return;
    int idx = getRenderSettingsMaterialIdx();
    if (idx < 0 || idx >= getCurrFlame().getSolidRenderSettings().getMaterials().size())
      return;
    setNoRefresh(true);
    try {
      owner.getFrameControlsUtil().valueChangedByTextField(getCurrFlame().getSolidRenderSettings().getMaterials().get(idx), pSlider, pTextField, pProperty, pSliderScale, 0.0);
      owner.refreshFlameImage(true, false, 1, true, pAllowUseCache);
    }
    finally {
      setNoRefresh(false);
    }
  }

  private void solidRenderingMaterialTextFieldReset(JSlider pSlider, JWFNumberField pTextField, String pProperty, double pSliderScale, boolean pAllowUseCache) {
    if (isNoRefresh() || getCurrFlame() == null)
      return;
    int idx = getRenderSettingsMaterialIdx();
    if (idx < 0 || idx >= getCurrFlame().getSolidRenderSettings().getMaterials().size())
      return;
    setNoRefresh(true);
    try {
      pTextField.setValue(owner.getFrameControlsUtil().getRawPropertyValue(new Flame().getSolidRenderSettings().getMaterials().get(0), pProperty));
      owner.getFrameControlsUtil().valueChangedByTextField(getCurrFlame().getSolidRenderSettings().getMaterials().get(idx), pSlider, pTextField, pProperty, pSliderScale, 0.0);
      owner.refreshFlameImage(true, false, 1, true, pAllowUseCache);
    }
    finally {
      setNoRefresh(false);
    }
  }

  private void solidRenderingMaterialSliderChanged(JSlider pSlider, JWFNumberField pTextField, String pProperty, double pSliderScale, boolean pAllowUseCache) {
    if (isNoRefresh() || getCurrFlame() == null)
      return;
    int idx = getRenderSettingsMaterialIdx();
    if (idx < 0 || idx >= getCurrFlame().getSolidRenderSettings().getMaterials().size())
      return;
    setNoRefresh(true);
    try {
      owner.getFrameControlsUtil().valueChangedBySlider(getCurrFlame().getSolidRenderSettings().getMaterials().get(idx), pSlider, pTextField, pProperty, pSliderScale);
      owner.refreshFlameImage(true, false, 1, true, pAllowUseCache);
    }
    finally {
      setNoRefresh(false);
    }
  }

  private void solidRenderingLightTextFieldChanged(JSlider pSlider, JWFNumberField pTextField, String pProperty, double pSliderScale, boolean pAllowUseCache) {
    if (isNoRefresh() || getCurrFlame() == null)
      return;
    int idx = getRenderSettingsLightIdx();
    if (idx < 0 || idx >= getCurrFlame().getSolidRenderSettings().getLights().size())
      return;
    setNoRefresh(true);
    try {
      owner.getFrameControlsUtil().valueChangedByTextField(getCurrFlame().getSolidRenderSettings().getLights().get(idx), pSlider, pTextField, pProperty, pSliderScale, 0.0);
      owner.refreshFlameImage(true, false, 1, true, pAllowUseCache);
    }
    finally {
      setNoRefresh(false);
    }
  }

  private void solidRenderingLightTextFieldReset(JSlider pSlider, JWFNumberField pTextField, String pProperty, double pSliderScale, boolean pAllowUseCache) {
    if (isNoRefresh() || getCurrFlame() == null)
      return;
    int idx = getRenderSettingsLightIdx();
    if (idx < 0 || idx >= getCurrFlame().getSolidRenderSettings().getLights().size())
      return;
    setNoRefresh(true);
    try {
      pTextField.setValue(owner.getFrameControlsUtil().getRawPropertyValue(new Flame().getSolidRenderSettings().getLights().get(0), pProperty));
      owner.getFrameControlsUtil().valueChangedByTextField(getCurrFlame().getSolidRenderSettings().getLights().get(idx), pSlider, pTextField, pProperty, pSliderScale, 0.0);
      owner.refreshFlameImage(true, false, 1, true, pAllowUseCache);
    }
    finally {
      setNoRefresh(false);
    }
  }

  private int getRenderSettingsLightIdx() {
    return data.tinaSolidRenderingSelectedLightCmb.getSelectedIndex();
  }

  private void solidRenderingLightSliderChanged(JSlider pSlider, JWFNumberField pTextField, String pProperty, double pSliderScale, boolean pAllowUseCache) {
    if (isNoRefresh() || getCurrFlame() == null)
      return;
    int idx = getRenderSettingsLightIdx();
    if (idx < 0 || idx >= getCurrFlame().getSolidRenderSettings().getLights().size())
      return;
    setNoRefresh(true);
    try {
      owner.getFrameControlsUtil().valueChangedBySlider(getCurrFlame().getSolidRenderSettings().getLights().get(idx), pSlider, pTextField, pProperty, pSliderScale);
      owner.refreshFlameImage(true, false, 1, true, pAllowUseCache);
    }
    finally {
      setNoRefresh(false);
    }
  }

  private int getRenderSettingsMaterialIdx() {
    return data.tinaSolidRenderingSelectedMaterialCmb.getSelectedIndex();
  }

  public void solidRenderingMaterialDiffuseREd_changed() {
    solidRenderingMaterialTextFieldChanged(data.tinaSolidRenderingMaterialDiffuseSlider, data.tinaSolidRenderingMaterialDiffuseREd, "diffuse", TinaController.SLIDER_SCALE_CENTRE, true);
  }

  public void solidRenderingAOIntensityREd_changed() {
    solidRenderingTextFieldChanged(data.tinaSolidRenderingAOIntensitySlider, data.tinaSolidRenderingAOIntensityREd, "aoIntensity", TinaController.SLIDER_SCALE_CENTRE, true);
  }

  public void solidRenderingAOSearchRadiusREd_changed() {
    solidRenderingTextFieldChanged(data.tinaSolidRenderingAOSearchRadiusSlider, data.tinaSolidRenderingAOSearchRadiusREd, "aoSearchRadius", TinaController.SLIDER_SCALE_CENTRE, false);
  }

  public void solidRenderingAOBlurRadiusREd_changed() {
    solidRenderingTextFieldChanged(data.tinaSolidRenderingAOBlurRadiusSlider, data.tinaSolidRenderingAOBlurRadiusREd, "aoBlurRadius", TinaController.SLIDER_SCALE_CENTRE, false);
  }

  public void solidRenderingAOFalloffREd_changed() {
    solidRenderingTextFieldChanged(data.tinaSolidRenderingAOFalloffSlider, data.tinaSolidRenderingAOFalloffREd, "aoFalloff", TinaController.SLIDER_SCALE_CENTRE, false);
  }

  public void solidRenderingAORadiusSamplesREd_changed() {
    solidRenderingTextFieldChanged(data.tinaSolidRenderingAORadiusSamplesSlider, data.tinaSolidRenderingAORadiusSamplesREd, "aoRadiusSamples", 1.0, false);
  }

  public void solidRenderingAOAzimuthSamplesREd_changed() {
    solidRenderingTextFieldChanged(data.tinaSolidRenderingAOAzimuthSamplesSlider, data.tinaSolidRenderingAOAzimuthSamplesREd, "aoAzimuthSamples", 1.0, false);
  }

  public void solidRenderingAOAffectDiffuseREd_changed() {
    solidRenderingTextFieldChanged(data.tinaSolidRenderingAOAffectDiffuseSlider, data.tinaSolidRenderingAOAffectDiffuseREd, "aoAffectDiffuse", TinaController.SLIDER_SCALE_CENTRE, false);
  }

  public void solidRenderingMaterialAmbientREd_changed() {
    solidRenderingMaterialTextFieldChanged(data.tinaSolidRenderingMaterialAmbientSlider, data.tinaSolidRenderingMaterialAmbientREd, "ambient", TinaController.SLIDER_SCALE_CENTRE, true);
  }

  public void solidRenderingMaterialSpecularREd_changed() {
    solidRenderingMaterialTextFieldChanged(data.tinaSolidRenderingMaterialSpecularSlider, data.tinaSolidRenderingMaterialSpecularREd, "phong", TinaController.SLIDER_SCALE_CENTRE, true);
  }

  public void solidRenderingMaterialSpecularSharpnessREd_changed() {
    solidRenderingMaterialTextFieldChanged(data.tinaSolidRenderingMaterialSpecularSharpnessSlider, data.tinaSolidRenderingMaterialSpecularSharpnessREd, "phongSize", TinaController.SLIDER_SCALE_CENTRE, true);
  }

  public void solidRenderingLightAltitudeREd_changed() {
    solidRenderingLightTextFieldChanged(data.tinaSolidRenderingLightAltitudeSlider, data.tinaSolidRenderingLightAltitudeREd, "altitude", TinaController.SLIDER_SCALE_CENTRE, !areShadowsEnabled());
  }

  public void solidRenderingLightAzimuthREd_changed() {
    solidRenderingLightTextFieldChanged(data.tinaSolidRenderingLightAzimuthSlider, data.tinaSolidRenderingLightAzimuthREd, "azimuth", TinaController.SLIDER_SCALE_CENTRE, !areShadowsEnabled());
  }

  public void solidRenderingLightIntensityREd_changed() {
    solidRenderingLightTextFieldChanged(data.tinaSolidRenderingLightIntensitySlider, data.tinaSolidRenderingLightIntensityREd, "intensity", TinaController.SLIDER_SCALE_CENTRE, true);
  }

  public void solidRenderingShadowIntensityREd_changed() {
    solidRenderingLightTextFieldChanged(data.tinaSolidRenderingShadowIntensitySlider, data.tinaSolidRenderingShadowIntensityREd, "shadowIntensity", TinaController.SLIDER_SCALE_CENTRE, false);
  }

  public void solidRenderingAOIntensitySlider_stateChanged(ChangeEvent e) {
    solidRenderingSliderChanged(data.tinaSolidRenderingAOIntensitySlider, data.tinaSolidRenderingAOIntensityREd, "aoIntensity", TinaController.SLIDER_SCALE_CENTRE, true);
  }

  public void solidRenderingAOAffectDiffuseSlider_stateChanged(ChangeEvent e) {
    solidRenderingSliderChanged(data.tinaSolidRenderingAOAffectDiffuseSlider, data.tinaSolidRenderingAOAffectDiffuseREd, "aoAffectDiffuse", TinaController.SLIDER_SCALE_CENTRE, false);
  }

  public void solidRenderingAOSearchRadiusSlider_stateChanged(ChangeEvent e) {
    solidRenderingSliderChanged(data.tinaSolidRenderingAOSearchRadiusSlider, data.tinaSolidRenderingAOSearchRadiusREd, "aoSearchRadius", TinaController.SLIDER_SCALE_CENTRE, false);
  }

  public void solidRenderingAOBlurRadiusSlider_stateChanged(ChangeEvent e) {
    solidRenderingSliderChanged(data.tinaSolidRenderingAOBlurRadiusSlider, data.tinaSolidRenderingAOBlurRadiusREd, "aoBlurRadius", TinaController.SLIDER_SCALE_CENTRE, false);
  }

  public void solidRenderingAOFalloffSlider_stateChanged(ChangeEvent e) {
    solidRenderingSliderChanged(data.tinaSolidRenderingAOFalloffSlider, data.tinaSolidRenderingAOFalloffREd, "aoFalloff", TinaController.SLIDER_SCALE_CENTRE, false);
  }

  public void solidRenderingAORadiusSamplesSlider_stateChanged(ChangeEvent e) {
    solidRenderingSliderChanged(data.tinaSolidRenderingAORadiusSamplesSlider, data.tinaSolidRenderingAORadiusSamplesREd, "aoRadiusSamples", 1.0, false);
  }

  public void solidRenderingAOAzimuthSamplesSlider_stateChanged(ChangeEvent e) {
    solidRenderingSliderChanged(data.tinaSolidRenderingAOAzimuthSamplesSlider, data.tinaSolidRenderingAOAzimuthSamplesREd, "aoAzimuthSamples", 1.0, false);
  }

  public void solidRenderingMaterialDiffuseSlider_stateChanged(ChangeEvent e) {
    solidRenderingMaterialSliderChanged(data.tinaSolidRenderingMaterialDiffuseSlider, data.tinaSolidRenderingMaterialDiffuseREd, "diffuse", TinaController.SLIDER_SCALE_CENTRE, true);
  }

  public void solidRenderingMaterialAmbientSlider_stateChanged(ChangeEvent e) {
    solidRenderingMaterialSliderChanged(data.tinaSolidRenderingMaterialAmbientSlider, data.tinaSolidRenderingMaterialAmbientREd, "ambient", TinaController.SLIDER_SCALE_CENTRE, true);
  }

  public void solidRenderingMaterialSpecularSlider_stateChanged(ChangeEvent e) {
    solidRenderingMaterialSliderChanged(data.tinaSolidRenderingMaterialSpecularSlider, data.tinaSolidRenderingMaterialSpecularREd, "phong", TinaController.SLIDER_SCALE_CENTRE, true);
  }

  public void solidRenderingMaterialSpecularSharpnessSlider_stateChanged(ChangeEvent e) {
    solidRenderingMaterialSliderChanged(data.tinaSolidRenderingMaterialSpecularSharpnessSlider, data.tinaSolidRenderingMaterialSpecularSharpnessREd, "phongSize", TinaController.SLIDER_SCALE_CENTRE, true);
  }

  public void solidRenderingLightAltitudeSlider_stateChanged(ChangeEvent e) {
    solidRenderingLightSliderChanged(data.tinaSolidRenderingLightAltitudeSlider, data.tinaSolidRenderingLightAltitudeREd, "altitude", TinaController.SLIDER_SCALE_CENTRE, !areShadowsEnabled());
  }

  private boolean areShadowsEnabled() {
    Flame flame = getCurrFlame();
    return flame != null && flame.getSolidRenderSettings().isSolidRenderingEnabled() && !ShadowType.OFF.equals(flame.getSolidRenderSettings().getShadowType());
  }

  public void solidRenderingLightAzimuthSlider_stateChanged(ChangeEvent e) {
    solidRenderingLightSliderChanged(data.tinaSolidRenderingLightAzimuthSlider, data.tinaSolidRenderingLightAzimuthREd, "azimuth", TinaController.SLIDER_SCALE_CENTRE, !areShadowsEnabled());
  }

  public void solidRenderingLightIntensitySlider_stateChanged(ChangeEvent e) {
    solidRenderingLightSliderChanged(data.tinaSolidRenderingLightIntensitySlider, data.tinaSolidRenderingLightIntensityREd, "intensity", TinaController.SLIDER_SCALE_CENTRE, true);
  }

  public void solidRenderingShadowIntensitySlider_stateChanged(ChangeEvent e) {
    solidRenderingLightSliderChanged(data.tinaSolidRenderingShadowIntensitySlider, data.tinaSolidRenderingShadowIntensityREd, "shadowIntensity", TinaController.SLIDER_SCALE_CENTRE, false);
  }

  public void solidRenderingMaterialRemoveReflMapBtn_clicked() {
    MaterialSettings material = getSolidRenderingSelectedMaterial();
    if (material != null) {
      owner.saveUndoPoint();
      material.setReflMapFilename(null);
      refreshReflMapColorIndicator();
      owner.refreshFlameImage(true, false, 1, true, true);
    }
  }

  public void solidRenderingMaterialSelectReflMapBtn_clicked() {
    MaterialSettings material = getSolidRenderingSelectedMaterial();
    if (material != null) {
      JFileChooser chooser = new ImageFileChooser(Tools.FILEEXT_PNG);
      if (Prefs.getPrefs().getInputImagePath() != null) {
        try {
          if (getCurrFlame().getBGImageFilename().length() > 0) {
            chooser.setSelectedFile(new File(getCurrFlame().getBGImageFilename()));
          }
          else {
            chooser.setCurrentDirectory(new File(Prefs.getPrefs().getInputImagePath()));
          }
        }
        catch (Exception ex) {
          ex.printStackTrace();
        }
      }
      if (chooser.showOpenDialog(owner.getFlamePanel()) == JFileChooser.APPROVE_OPTION) {
        File file = chooser.getSelectedFile();
        try {
          String filename = file.getAbsolutePath();
          WFImage img = RessourceManager.getImage(filename);
          if (img.getImageWidth() < 2 || img.getImageHeight() < 2 || !(img instanceof SimpleImage)) {
            throw new Exception("Invalid image");
          }
          Prefs.getPrefs().setLastInputImageFile(file);

          owner.saveUndoPoint();
          material.setReflMapFilename(filename);

          refreshReflMapColorIndicator();
          owner.refreshFlameImage(true, false, 1, true, false);
        }
        catch (Throwable ex) {
          owner.errorHandler.handleError(ex);
        }
      }
    }
  }

  private void refreshReflMapColorIndicator() {
    MaterialSettings material = getSolidRenderingSelectedMaterial();
    Color color = Color.BLACK;
    if (material != null && material.getReflMapFilename() != null && !material.getReflMapFilename().isEmpty()) {
      try {
        WFImage img = RessourceManager.getImage(material.getReflMapFilename());
        if (img instanceof SimpleImage) {
          SimpleImage sImg = (SimpleImage) img;
          int samples = 6;
          int dx = sImg.getImageWidth() / samples;
          int dy = sImg.getImageHeight() / samples;
          double r = 0.0, g = 0.0, b = 0.0;
          for (int x = 0; x < sImg.getImageWidth(); x += dx) {
            for (int y = 0; y < sImg.getImageHeight(); y += dy) {
              r += sImg.getRValue(x, y);
              g += sImg.getGValue(x, y);
              b += sImg.getBValue(x, y);
            }
          }
          color = new Color(Tools.roundColor(r / (samples * samples)), Tools.roundColor(g / (samples * samples)), Tools.roundColor(b / (samples * samples)));
        }
        else {
          color = Color.RED;
        }
      }
      catch (Exception e) {
        e.printStackTrace();
      }
    }
    data.tinaSolidRenderingMaterialReflMapBtn.setBackground(color);
  }

  public void solidRenderingMaterialReflectionMapIntensityREd_changed() {
    solidRenderingMaterialTextFieldChanged(data.tinaSolidRenderingMaterialReflectionMapIntensitySlider, data.tinaSolidRenderingMaterialReflectionMapIntensityREd, "reflMapIntensity", TinaController.SLIDER_SCALE_CENTRE, true);
  }

  public void solidRenderingMaterialReflectionMapIntensitySlider_stateChanged(ChangeEvent e) {
    solidRenderingMaterialSliderChanged(data.tinaSolidRenderingMaterialReflectionMapIntensitySlider, data.tinaSolidRenderingMaterialReflectionMapIntensityREd, "reflMapIntensity", TinaController.SLIDER_SCALE_CENTRE, true);
  }

  public void solidRenderingShadowTypeCmb_changed() {
    if (!isNoRefresh()) {
      Flame flame = getCurrFlame();
      if (flame != null) {
        SolidRenderSettings settings = flame.getSolidRenderSettings();
        owner.saveUndoPoint();
        settings.setShadowType((ShadowType) data.tinaSolidRenderingShadowTypeCmb.getSelectedItem());
        enableControls();
        owner.refreshFlameImage(true, false, 1, true, false);
      }
    }
  }

  public void solidRenderingShadowTypeCmb_reset() {
    if (!isNoRefresh()) {
      data.tinaSolidRenderingShadowTypeCmb.setSelectedItem(new Flame().getSolidRenderSettings().getShadowType());
      solidRenderingShadowTypeCmb_changed();
    }
  }

  public void solidRenderingShadowmapSizeCmb_changed() {
    if (!isNoRefresh()) {
      Flame flame = getCurrFlame();
      if (flame != null) {
        SolidRenderSettings settings = flame.getSolidRenderSettings();
        owner.saveUndoPoint();
        settings.setShadowmapSize(Integer.parseInt((String) data.tinaSolidRenderingShadowmapSizeCmb.getSelectedItem()));
        owner.refreshFlameImage(true, false, 1, true, false);
      }
    }
  }

  public void solidRenderingShadowmapSizeCmb_reset() {
    if (!isNoRefresh()) {
      data.tinaSolidRenderingShadowmapSizeCmb.setSelectedItem(String.valueOf(new Flame().getSolidRenderSettings().getShadowmapSize()));
      solidRenderingShadowmapSizeCmb_changed();
    }
  }

  public void solidRenderingShadowSmoothRadiusREd_changed() {
    solidRenderingTextFieldChanged(data.tinaSolidRenderingShadowSmoothRadiusSlider, data.tinaSolidRenderingShadowSmoothRadiusREd, "shadowSmoothRadius", TinaController.SLIDER_SCALE_CENTRE, false);
  }

  public void solidRenderingShadowmapBiasREd_changed() {
    solidRenderingTextFieldChanged(data.tinaSolidRenderingShadowmapBiasSlider, data.tinaSolidRenderingShadowmapBiasREd, "shadowmapBias", TinaController.SLIDER_SCALE_CENTRE, false);
  }

  public void solidRenderingShadowmapBiasSlider_stateChanged(ChangeEvent e) {
    solidRenderingSliderChanged(data.tinaSolidRenderingShadowmapBiasSlider, data.tinaSolidRenderingShadowmapBiasREd, "shadowmapBias", TinaController.SLIDER_SCALE_CENTRE, false);
  }

  public void solidRenderingShadowSmoothRadiusSlider_stateChanged(ChangeEvent e) {
    solidRenderingSliderChanged(data.tinaSolidRenderingShadowSmoothRadiusSlider, data.tinaSolidRenderingShadowSmoothRadiusREd, "shadowSmoothRadius", TinaController.SLIDER_SCALE_CENTRE, false);
  }

  public void solidRenderingPostBokehActivationSlider_stateChanged(ChangeEvent e) {
    solidRenderingSliderChanged(data.postBokehActivationSlider, data.postBokehActivationREd, "postBokehActivation", TinaController.SLIDER_SCALE_CENTRE, true);
  }

  public void solidRenderingPostBokehSizeREd_changed() {
    solidRenderingTextFieldChanged(data.postBokehSizeSlider, data.postBokehSizeREd, "postBokehSize", TinaController.SLIDER_SCALE_CENTRE, true);
  }

  public void solidRenderingPostBokehBrightnessSlider_stateChanged(ChangeEvent e) {
    solidRenderingSliderChanged(data.postBokehBrightnessSlider, data.postBokehBrightnessREd, "postBokehBrightness", TinaController.SLIDER_SCALE_CENTRE, true);
  }

  public void solidRenderingPostBokehIntensityREd_changed() {
    solidRenderingTextFieldChanged(data.postBokehIntensitySlider, data.postBokehIntensityREd, "postBokehIntensity", TinaController.SLIDER_SCALE_CENTRE, true);
  }

  public void solidRenderingPostBokehSizeSlider_stateChanged(ChangeEvent e) {
    solidRenderingSliderChanged(data.postBokehSizeSlider, data.postBokehSizeREd, "postBokehSize", TinaController.SLIDER_SCALE_CENTRE, true);
  }

  public void solidRenderingPostBokehIntensitySlider_stateChanged(ChangeEvent e) {
    solidRenderingSliderChanged(data.postBokehIntensitySlider, data.postBokehIntensityREd, "postBokehIntensity", TinaController.SLIDER_SCALE_CENTRE, true);
  }

  public void solidRenderingPostBokehFilterKernelCmb_changed() {
    if (!isNoRefresh()) {
      Flame flame = getCurrFlame();
      if (flame != null) {
        SolidRenderSettings settings = flame.getSolidRenderSettings();
        owner.saveUndoPoint();
        settings.setPostBokehFilterKernel((FilterKernelType) data.postBokehFilterKernelCmb.getSelectedItem());
      }
    }
  }

  public void solidRenderingPostBokehBrightnessREd_changed() {
    solidRenderingTextFieldChanged(data.postBokehBrightnessSlider, data.postBokehBrightnessREd, "postBokehBrightness", TinaController.SLIDER_SCALE_CENTRE, true);
  }

  public void solidRenderingPostBokehActivationREd_changed() {
    solidRenderingTextFieldChanged(data.postBokehActivationSlider, data.postBokehActivationREd, "postBokehActivation", TinaController.SLIDER_SCALE_CENTRE, true);
  }

  public void fillFilterKernelCmb(FilteringType filteringType) {
    data.filterKernelCmb.removeAllItems();
    switch (filteringType) {
      case GLOBAL_SHARPENING:
        for (FilterKernelType kernel : FilterKernelType.getSharpeningFilters()) {
          data.filterKernelCmb.addItem(kernel);
        }
        break;
      case GLOBAL_SMOOTHING:
        for (FilterKernelType kernel : FilterKernelType.getSmoothingFilters()) {
          data.filterKernelCmb.addItem(kernel);
        }
        break;
      case ADAPTIVE:
        for (FilterKernelType kernel : FilterKernelType.getAdapativeFilters()) {
          data.filterKernelCmb.addItem(kernel);
        }
        break;
    }
  }

  private void flameTextFieldReset(JSlider pSlider, JWFNumberField pTextField, String pProperty, double pSliderScale, boolean pAllowUseCache) {
    if (isNoRefresh() || pTextField == null || !pTextField.isEnabled() || getCurrFlame() == null) {
      return;
    }
    setNoRefresh(true);
    try {
      pTextField.setValue(owner.getFrameControlsUtil().getRawPropertyValue(new Flame(), pProperty));
      owner.getFrameControlsUtil().valueChangedByTextField(getCurrFlame(), pSlider, pTextField, pProperty, pSliderScale, 0.0);
      owner.refreshFlameImage(true, false, 1, true, pAllowUseCache);
    }
    finally {
      setNoRefresh(false);
    }
  }

  private void camDOFParamFieldReset(JSlider pSlider, JWFNumberField pTextField, String pProperty, double pSliderScale, boolean pAllowUseCache) {
    if (isNoRefresh() || pTextField == null || !pTextField.isEnabled() || getCurrFlame() == null) {
      return;
    }
    setNoRefresh(true);
    try {
      Flame newFlame = new Flame();
      newFlame.setCamDOFShape((DOFBlurShapeType) data.dofDOFShapeCmb.getSelectedItem());
      newFlame.getCamDOFShape().getDOFBlurShape().setDefaultParams(newFlame);
      pTextField.setValue(owner.getFrameControlsUtil().getRawPropertyValue(newFlame, pProperty));
      owner.getFrameControlsUtil().valueChangedByTextField(getCurrFlame(), pSlider, pTextField, pProperty, pSliderScale, 0.0);
      owner.refreshFlameImage(true, false, 1, true, pAllowUseCache);
    }
    finally {
      setNoRefresh(false);
    }
  }

  public void cameraRollREd_reset() {
    flameTextFieldReset(data.cameraRollSlider, data.cameraRollREd, "camRoll", 1.0, false);
  }

  public void cameraPitchREd_reset() {
    flameTextFieldReset(data.cameraPitchSlider, data.cameraPitchREd, "camPitch", 1.0, false);
  }

  public void cameraYawREd_reset() {
    flameTextFieldReset(data.cameraYawSlider, data.cameraYawREd, "camYaw", 1.0, false);
  }

  public void cameraBankREd_reset() {
    flameTextFieldReset(data.cameraBankSlider, data.cameraBankREd, "camBank", 1.0, false);
  }

  public void cameraPerspectiveREd_reset() {
    flameTextFieldReset(data.cameraPerspectiveSlider, data.cameraPerspectiveREd, "camPerspective", TinaController.SLIDER_SCALE_PERSPECTIVE, false);
  }

  public void cameraCentreXREd_reset() {
    flameTextFieldReset(data.cameraCentreXSlider, data.cameraCentreXREd, "centreX", TinaController.SLIDER_SCALE_CENTRE, false);
  }

  public void cameraCentreYREd_reset() {
    flameTextFieldReset(data.cameraCentreYSlider, data.cameraCentreYREd, "centreY", TinaController.SLIDER_SCALE_CENTRE, false);
  }

  public void cameraZoomREd_reset() {
    flameTextFieldReset(data.cameraZoomSlider, data.cameraZoomREd, "camZoom", TinaController.SLIDER_SCALE_ZOOM, false);
  }

  public void pixelsPerUnitREd_reset() {
    flameTextFieldReset(data.pixelsPerUnitSlider, data.pixelsPerUnitREd, "pixelsPerUnit", 1.0, false);
  }

  public void camPosXREd_reset() {
    flameTextFieldReset(data.camPosXSlider, data.camPosXREd, "camPosX", TinaController.SLIDER_SCALE_CENTRE, false);
  }

  public void camPosYREd_reset() {
    flameTextFieldReset(data.camPosYSlider, data.camPosYREd, "camPosY", TinaController.SLIDER_SCALE_CENTRE, false);
  }

  public void camPosZREd_reset() {
    flameTextFieldReset(data.camPosZSlider, data.camPosZREd, "camPosZ", TinaController.SLIDER_SCALE_CENTRE, false);
  }

  public void cameraDOFREd_reset() {
    flameTextFieldReset(data.cameraDOFSlider, data.cameraDOFREd, "camDOF", TinaController.SLIDER_SCALE_DOF, false);
  }

  public void cameraDOFAreaREd_reset() {
    flameTextFieldReset(data.cameraDOFAreaSlider, data.cameraDOFAreaREd, "camDOFArea", TinaController.SLIDER_SCALE_DOF_AREA, false);
  }

  public void cameraDOFExponentREd_reset() {
    flameTextFieldReset(data.cameraDOFExponentSlider, data.cameraDOFExponentREd, "camDOFExponent", TinaController.SLIDER_SCALE_DOF_EXPONENT, false);
  }

  public void camZREd_reset() {
    flameTextFieldReset(data.camZSlider, data.camZREd, "camZ", TinaController.SLIDER_SCALE_ZPOS, false);
  }

  public void focusXREd_reset() {
    flameTextFieldReset(data.focusXSlider, data.focusXREd, "focusX", TinaController.SLIDER_SCALE_ZPOS, false);
  }

  public void focusYREd_reset() {
    flameTextFieldReset(data.focusYSlider, data.focusYREd, "focusY", TinaController.SLIDER_SCALE_ZPOS, false);
  }

  public void focusZREd_reset() {
    flameTextFieldReset(data.focusZSlider, data.focusZREd, "focusZ", TinaController.SLIDER_SCALE_ZPOS, false);
  }

  public void diminishZREd_reset() {
    flameTextFieldReset(data.dimishZSlider, data.dimishZREd, "dimishZ", TinaController.SLIDER_SCALE_ZPOS, false);
  }

  public void dimishZColorBtn_reset() {
    Flame newFlame = new Flame();
    getCurrFlame().setDimishZRed(newFlame.getDimishZRed());
    getCurrFlame().setDimishZGreen(newFlame.getDimishZGreen());
    getCurrFlame().setDimishZBlue(newFlame.getDimishZBlue());
    refreshDimishZColorIndicator();
    owner.refreshFlameImage(true, false, 1, true, false);
  }

  public void dimZDistanceREd_reset() {
    flameTextFieldReset(data.dimZDistanceSlider, data.dimZDistanceREd, "dimZDistance", TinaController.SLIDER_SCALE_ZPOS, false);
  }

  public void brightnessREd_reset() {
    flameTextFieldReset(data.brightnessSlider, data.brightnessREd, "brightness", TinaController.SLIDER_SCALE_BRIGHTNESS_CONTRAST_VIBRANCY, true);
  }

  public void lowDensityBrightnessREd_reset() {
    flameTextFieldReset(data.lowDensityBrightnessSlider, data.lowDensityBrightnessREd, "lowDensityBrightness", TinaController.SLIDER_SCALE_BRIGHTNESS_CONTRAST_VIBRANCY, true);
  }

  public void gammaREd_reset() {
    flameTextFieldReset(data.gammaSlider, data.gammaREd, "gamma", TinaController.SLIDER_SCALE_GAMMA, true);
  }

  public void gammaThresholdREd_reset() {
    flameTextFieldReset(data.gammaThresholdSlider, data.gammaThresholdREd, "gammaThreshold", TinaController.SLIDER_SCALE_GAMMA_THRESHOLD, true);
  }

  public void contrastREd_reset() {
    flameTextFieldReset(data.contrastSlider, data.contrastREd, "contrast", TinaController.SLIDER_SCALE_BRIGHTNESS_CONTRAST_VIBRANCY, true);
  }

  public void balanceRedREd_reset() {
    flameTextFieldReset(data.balanceRedSlider, data.balanceRedREd, "balanceRed", TinaController.SLIDER_SCALE_BRIGHTNESS_CONTRAST_VIBRANCY, true);
  }

  public void balanceGreenREd_reset() {
    flameTextFieldReset(data.balanceGreenSlider, data.balanceGreenREd, "balanceGreen", TinaController.SLIDER_SCALE_BRIGHTNESS_CONTRAST_VIBRANCY, true);
  }

  public void balanceBlueREd_reset() {
    flameTextFieldReset(data.balanceBlueSlider, data.balanceBlueREd, "balanceBlue", TinaController.SLIDER_SCALE_BRIGHTNESS_CONTRAST_VIBRANCY, true);
  }

  public void whiteLevelREd_reset() {
    flameTextFieldReset(data.whiteLevelSlider, data.whiteLevelREd, "whiteLevel", 1.0, true);
  }

  public void vibrancyREd_reset() {
    flameTextFieldReset(data.vibrancySlider, data.vibrancyREd, "vibrancy", TinaController.SLIDER_SCALE_BRIGHTNESS_CONTRAST_VIBRANCY, true);
  }

  public void saturationREd_reset() {
    flameTextFieldReset(data.saturationSlider, data.saturationREd, "saturation", TinaController.SLIDER_SCALE_BRIGHTNESS_CONTRAST_VIBRANCY, true);
  }

  public void foregroundOpacityREd_reset() {
    flameTextFieldReset(data.foregroundOpacitySlider, data.foregroundOpacityField, "foregroundOpacity", TinaController.SLIDER_SCALE_POST_NOISE_FILTER_THRESHOLD, true);
  }

  public void spatialOversamplingREd_reset() {
    flameTextFieldReset(data.tinaSpatialOversamplingSlider, data.tinaSpatialOversamplingREd, "spatialOversampling", 1.0, false);
    owner.refreshFilterKernelPreviewImg();
  }

  public void filterRadiusREd_reset() {
    flameTextFieldReset(data.filterRadiusSlider, data.filterRadiusREd, "spatialFilterRadius", TinaController.SLIDER_SCALE_FILTER_RADIUS, false);
    owner.refreshFilterKernelPreviewImg();
  }

  public void filterSharpnessREd_reset() {
    flameTextFieldReset(data.tinaFilterSharpnessSlider, data.tinaFilterSharpnessREd, "spatialFilterSharpness", TinaController.SLIDER_SCALE_FILTER_RADIUS, false);
  }

  public void filterLowDensityREd_reset() {
    flameTextFieldReset(data.tinaFilterLowDensitySlider, data.tinaFilterLowDensityREd, "spatialFilterLowDensity", TinaController.SLIDER_SCALE_FILTER_RADIUS, false);
  }

  public void xFormAntialiasAmountREd_reset() {
    flameTextFieldReset(data.xFormAntialiasAmountSlider, data.xFormAntialiasAmountREd, "antialiasAmount", TinaController.SLIDER_SCALE_COLOR, false);
  }

  public void xFormAntialiasRadiusREd_reset() {
    flameTextFieldReset(data.xFormAntialiasRadiusSlider, data.xFormAntialiasRadiusREd, "antialiasRadius", TinaController.SLIDER_SCALE_COLOR, false);
  }

  public void deRadiusREd_reset() {
    flameTextFieldReset(data.deRadiusSlider, data.deRadiusREd, "deRadius", TinaController.SLIDER_SCALE_COLOR, false);
  }

  public void deCurveREd_reset() {
    flameTextFieldReset(data.deCurveSlider, data.deCurveREd, "deCurve", TinaController.SLIDER_SCALE_COLOR, false);
  }

  public void deComparisonLineREd_reset() {
    flameTextFieldReset(data.deComparisonLineSlider, data.deComparisonLineREd, "deComparisonLine", TinaController.SLIDER_SCALE_COLOR, false);
  }

  public void tinaOptiXDenoiserBlendField_reset() {
    flameTextFieldReset(data.tinaOptiXDenoiserBlendSlider, data.tinaOptiXDenoiserBlendField, "postOptiXDenoiserBlend", TinaController.SLIDER_SCALE_POST_OPTIX_DENOISER_BLEND, true);
  }

  public void solidRenderingAOIntensityREd_reset() {
    solidRenderingTextFieldReset(data.tinaSolidRenderingAOIntensitySlider, data.tinaSolidRenderingAOIntensityREd, "aoIntensity", TinaController.SLIDER_SCALE_CENTRE, true);
  }

  public void solidRenderingAOSearchRadiusREd_reset() {
    solidRenderingTextFieldReset(data.tinaSolidRenderingAOSearchRadiusSlider, data.tinaSolidRenderingAOSearchRadiusREd, "aoSearchRadius", TinaController.SLIDER_SCALE_CENTRE, false);
  }

  public void solidRenderingAOBlurRadiusREd_reset() {
    solidRenderingTextFieldReset(data.tinaSolidRenderingAOBlurRadiusSlider, data.tinaSolidRenderingAOBlurRadiusREd, "aoBlurRadius", TinaController.SLIDER_SCALE_CENTRE, false);
  }

  public void solidRenderingAOFalloffREd_reset() {
    solidRenderingTextFieldReset(data.tinaSolidRenderingAOFalloffSlider, data.tinaSolidRenderingAOFalloffREd, "aoFalloff", TinaController.SLIDER_SCALE_CENTRE, false);
  }

  public void solidRenderingAORadiusSamplesREd_reset() {
    solidRenderingTextFieldReset(data.tinaSolidRenderingAORadiusSamplesSlider, data.tinaSolidRenderingAORadiusSamplesREd, "aoRadiusSamples", 1.0, false);
  }

  public void solidRenderingAOAzimuthSamplesREd_reset() {
    solidRenderingTextFieldReset(data.tinaSolidRenderingAOAzimuthSamplesSlider, data.tinaSolidRenderingAOAzimuthSamplesREd, "aoAzimuthSamples", 1.0, false);
  }

  public void solidRenderingAOAffectDiffuseREd_reset() {
    solidRenderingTextFieldReset(data.tinaSolidRenderingAOAffectDiffuseSlider, data.tinaSolidRenderingAOAffectDiffuseREd, "aoAffectDiffuse", TinaController.SLIDER_SCALE_CENTRE, false);
  }

  public void solidRenderingShadowSmoothRadiusREd_reset() {
    solidRenderingTextFieldReset(data.tinaSolidRenderingShadowSmoothRadiusSlider, data.tinaSolidRenderingShadowSmoothRadiusREd, "shadowSmoothRadius", TinaController.SLIDER_SCALE_CENTRE, false);
  }

  public void solidRenderingShadowmapBiasREd_reset() {
    solidRenderingTextFieldReset(data.tinaSolidRenderingShadowmapBiasSlider, data.tinaSolidRenderingShadowmapBiasREd, "shadowmapBias", TinaController.SLIDER_SCALE_CENTRE, false);
  }

  public void solidRenderingMaterialDiffuseREd_reset() {
    solidRenderingMaterialTextFieldReset(data.tinaSolidRenderingMaterialDiffuseSlider, data.tinaSolidRenderingMaterialDiffuseREd, "diffuse", TinaController.SLIDER_SCALE_CENTRE, true);
  }

  public void solidRenderingMaterialAmbientREd_reset() {
    solidRenderingMaterialTextFieldReset(data.tinaSolidRenderingMaterialAmbientSlider, data.tinaSolidRenderingMaterialAmbientREd, "ambient", TinaController.SLIDER_SCALE_CENTRE, true);
  }

  public void solidRenderingMaterialSpecularREd_reset() {
    solidRenderingMaterialTextFieldReset(data.tinaSolidRenderingMaterialSpecularSlider, data.tinaSolidRenderingMaterialSpecularREd, "phong", TinaController.SLIDER_SCALE_CENTRE, true);
  }

  public void solidRenderingMaterialSpecularSharpnessREd_reset() {
    solidRenderingMaterialTextFieldReset(data.tinaSolidRenderingMaterialSpecularSharpnessSlider, data.tinaSolidRenderingMaterialSpecularSharpnessREd, "phongSize", TinaController.SLIDER_SCALE_CENTRE, true);
  }

  public void solidRenderingMaterialRemoveReflMapBtn_reset() {
    solidRenderingMaterialRemoveReflMapBtn_clicked();
  }

  public void solidRenderingMaterialReflectionMapIntensityREd_reset() {
    solidRenderingMaterialTextFieldReset(data.tinaSolidRenderingMaterialReflectionMapIntensitySlider, data.tinaSolidRenderingMaterialReflectionMapIntensityREd, "reflMapIntensity", TinaController.SLIDER_SCALE_CENTRE, true);
  }

  public void solidRenderingLightAltitudeREd_reset() {
    solidRenderingLightTextFieldReset(data.tinaSolidRenderingLightAltitudeSlider, data.tinaSolidRenderingLightAltitudeREd, "altitude", TinaController.SLIDER_SCALE_CENTRE, !areShadowsEnabled());
  }

  public void solidRenderingLightAzimuthREd_reset() {
    solidRenderingLightTextFieldReset(data.tinaSolidRenderingLightAzimuthSlider, data.tinaSolidRenderingLightAzimuthREd, "azimuth", TinaController.SLIDER_SCALE_CENTRE, !areShadowsEnabled());
  }

  public void solidRenderingLightColorBtn_reset() {
    DistantLight light = getSolidRenderingSelectedLight();
    if (light != null) {
      owner.undoManager.saveUndoPoint(getCurrFlame());
      DistantLight newLight = new Flame().getSolidRenderSettings().getLights().get(0);

      Color selectedColor = new Color(Tools.roundColor(newLight.getRed() * GammaCorrectionFilter.COLORSCL), Tools.roundColor(newLight.getGreen() * GammaCorrectionFilter.COLORSCL), Tools.roundColor(newLight.getBlue() * GammaCorrectionFilter.COLORSCL));
      setLightColor(light, selectedColor);
    }
  }

  public void solidRenderingLightIntensityREd_reset() {
    solidRenderingLightTextFieldReset(data.tinaSolidRenderingLightIntensitySlider, data.tinaSolidRenderingLightIntensityREd, "intensity", TinaController.SLIDER_SCALE_CENTRE, true);
  }

  public void solidRenderingShadowIntensityREd_reset() {
    solidRenderingLightTextFieldReset(data.tinaSolidRenderingShadowIntensitySlider, data.tinaSolidRenderingShadowIntensityREd, "shadowIntensity", TinaController.SLIDER_SCALE_CENTRE, false);
  }

  public void postSymmetryCmb_reset() {
    Flame flame = getCurrFlame();
    if (flame != null && !isNoRefresh() && flame.getPostSymmetryType() != new Flame().getPostSymmetryType()) {
      setPostSymmetryType(flame, new Flame().getPostSymmetryType());
    }
  }

  public void postSymmetryDistanceREd_reset() {
    flameTextFieldReset(data.postSymmetryDistanceSlider, data.postSymmetryDistanceREd, "postSymmetryDistance", TinaController.SLIDER_SCALE_CENTRE, false);
  }

  public void postSymmetryRotationREd_reset() {
    flameTextFieldReset(data.postSymmetryRotationSlider, data.postSymmetryRotationREd, "postSymmetryRotation", 1.0, false);
  }

  public void postSymmetryOrderREd_reset() {
    flameTextFieldReset(data.postSymmetryOrderSlider, data.postSymmetryOrderREd, "postSymmetryOrder", 1.0, false);
  }

  public void postSymmetryCentreXREd_reset() {
    flameTextFieldReset(data.postSymmetryCentreXSlider, data.postSymmetryCentreXREd, "postSymmetryCentreX", TinaController.SLIDER_SCALE_CENTRE, false);
  }

  public void postSymmetryAspectREd_reset() {
    flameTextFieldReset(data.postSymmetryAspectSlider, data.postSymmetryAspectREd, "postSymmetryAspect", TinaController.SLIDER_SCALE_CENTRE, false);
  }

  public void postSymmetryAngleREd_reset() {
    flameTextFieldReset(data.postSymmetryAngleSlider, data.postSymmetryAngleREd, "postSymmetryAngle", 1.0, false);
  }

  public void postSymmetryCentreYREd_reset() {
    flameTextFieldReset(data.postSymmetryCentreYSlider, data.postSymmetryCentreYREd, "postSymmetryCentreY", TinaController.SLIDER_SCALE_CENTRE, false);
  }

  public void motionBlurLengthREd_reset() {
    flameTextFieldReset(data.motionBlurLengthSlider, data.motionBlurLengthField, "motionBlurLength", 1.0, false);
  }

  public void motionBlurTimeStepREd_reset() {
    flameTextFieldReset(data.motionBlurTimeStepSlider, data.motionBlurTimeStepField, "motionBlurTimeStep", TinaController.SLIDER_SCALE_COLOR, false);
  }

  public void motionBlurDecayREd_reset() {
    flameTextFieldReset(data.motionBlurDecaySlider, data.motionBlurDecayField, "motionBlurDecay", TinaController.SLIDER_SCALE_ZOOM, false);
  }

  public void flameFPSField_reset() {
    flameTextFieldReset(null, data.flameFPSField, "fps", 1.0, false);
  }

  public void dofDOFShapeCmb_reset() {
    data.dofDOFShapeCmb.setSelectedItem(new Flame().getCamDOFShape());
    dofDOFShapeCmb_changed();
  }

  public void dofDOFScaleREd_reset() {
    camDOFParamFieldReset(data.dofDOFScaleSlider, data.dofDOFScaleREd, "camDOFScale", TinaController.SLIDER_SCALE_ZOOM, false);
  }

  public void dofDOFAngleREd_reset() {
    camDOFParamFieldReset(data.dofDOFAngleSlider, data.dofDOFAngleREd, "camDOFAngle", TinaController.SLIDER_SCALE_ZOOM, false);
  }

  public void dofDOFFadeREd_reset() {
    camDOFParamFieldReset(data.dofDOFFadeSlider, data.dofDOFFadeREd, "camDOFFade", TinaController.SLIDER_SCALE_ZOOM, false);
  }

  public void dofDOFParam1REd_reset() {
    camDOFParamFieldReset(data.dofDOFParam1Slider, data.dofDOFParam1REd, "camDOFParam1", TinaController.SLIDER_SCALE_ZOOM, false);
  }

  public void dofDOFParam2REd_reset() {
    camDOFParamFieldReset(data.dofDOFParam2Slider, data.dofDOFParam2REd, "camDOFParam2", TinaController.SLIDER_SCALE_ZOOM, false);
  }

  public void dofDOFParam3REd_reset() {
    camDOFParamFieldReset(data.dofDOFParam3Slider, data.dofDOFParam3REd, "camDOFParam3", TinaController.SLIDER_SCALE_ZOOM, false);
  }

  public void dofDOFParam4REd_reset() {
    camDOFParamFieldReset(data.dofDOFParam4Slider, data.dofDOFParam4REd, "camDOFParam4", TinaController.SLIDER_SCALE_ZOOM, false);
  }

  public void dofDOFParam5REd_reset() {
    camDOFParamFieldReset(data.dofDOFParam5Slider, data.dofDOFParam5REd, "camDOFParam5", TinaController.SLIDER_SCALE_ZOOM, false);
  }

  public void dofDOFParam6REd_reset() {
    camDOFParamFieldReset(data.dofDOFParam6Slider, data.dofDOFParam6REd, "camDOFParam6", TinaController.SLIDER_SCALE_ZOOM, false);
  }

  public void solidRenderingPostBokehIntensityREd_reset() {
    solidRenderingTextFieldReset(data.postBokehIntensitySlider, data.postBokehIntensityREd, "postBokehIntensity", TinaController.SLIDER_SCALE_CENTRE, true);
  }

  public void solidRenderingPostBokehSizeREd_reset() {
    solidRenderingTextFieldReset(data.postBokehSizeSlider, data.postBokehSizeREd, "postBokehSize", TinaController.SLIDER_SCALE_CENTRE, true);
  }

  public void solidRenderingPostBokehFilterKernelCmb_reset() {
    data.postBokehFilterKernelCmb.setSelectedItem(new Flame().getSolidRenderSettings().getPostBokehFilterKernel());
    solidRenderingPostBokehFilterKernelCmb_changed();
  }

  public void solidRenderingPostBokehBrightnessREd_reset() {
    solidRenderingTextFieldReset(data.postBokehBrightnessSlider, data.postBokehBrightnessREd, "postBokehBrightness", TinaController.SLIDER_SCALE_CENTRE, true);
  }

  public void solidRenderingPostBokehActivationREd_reset() {
    solidRenderingTextFieldReset(data.postBokehActivationSlider, data.postBokehActivationREd, "postBokehActivation", TinaController.SLIDER_SCALE_CENTRE, true);
  }

  public void postBlurRadiusREd_reset() {
    flameTextFieldReset(data.postBlurRadiusSlider, data.postBlurRadiusREd, "postBlurRadius", 1.0, false);
  }

  public void postBlurFadeREd_reset() {
    flameTextFieldReset(data.postBlurFadeSlider, data.postBlurFadeREd, "postBlurFade", TinaController.SLIDER_SCALE_AMBIENT, false);
  }

  public void postBlurFallOffREd_reset() {
    flameTextFieldReset(data.postBlurFallOffSlider, data.postBlurFallOffREd, "postBlurFallOff", TinaController.SLIDER_SCALE_AMBIENT, false);
  }

  public void zBufferScaleREd_reset() {
    flameTextFieldReset(data.tinaZBufferScaleSlider, data.tinaZBufferScaleREd, "zBufferScale", TinaController.SLIDER_SCALE_CENTRE, true);
  }

  public void zBufferBiasREd_reset() {
    flameTextFieldReset(data.tinaZBufferBiasSlider, data.tinaZBufferBiasREd, "zBufferBias", TinaController.SLIDER_SCALE_CENTRE, true);
  }

  public void zBufferShiftREd_reset() {
    flameTextFieldReset(data.tinaZBufferShiftSlider, data.tinaZBufferShiftREd, "zBufferShift", TinaController.SLIDER_SCALE_CENTRE, true);
  }

  public void aiDenoiserCmb_changed() {
    if (!isNoRefresh()) {
      Flame flame = getCurrFlame();
      if (flame != null) {
        owner.saveUndoPoint();
        flame.setAiPostDenoiser((AIPostDenoiserType) data.tinaAIPostDenoiserCmb.getSelectedItem());
        enableFilterUI();
        // owner.refreshFlameImage(true, false, 1, true, false);
      }
    }
  }

  public void aiDenoiserCmb_reset() {
    data.tinaAIPostDenoiserCmb.setSelectedItem(AIPostDenoiserFactory.getBestAvailableDenoiserType(Prefs.getPrefs().getTinaDefaultAIPostDenoiser()));
    enableFilterUI();
  }

  public void tinaAIPostDenoiseExternalImageBtn_clicked() {
    JFileChooser chooser = new ImageFileChooser(Tools.FILEEXT_PNG);
    if (Prefs.getPrefs().getInputImagePath() != null) {
      try {
        if (getCurrFlame().getBGImageFilename().length() > 0) {
          chooser.setSelectedFile(new File(getCurrFlame().getBGImageFilename()));
        }
        else {
          chooser.setCurrentDirectory(new File(Prefs.getPrefs().getInputImagePath()));
        }
      }
      catch (Exception ex) {
        ex.printStackTrace();
      }
    }
    if (chooser.showOpenDialog(rootPanel) == JFileChooser.APPROVE_OPTION) {
      File file = chooser.getSelectedFile();
      try {
        String filename = file.getAbsolutePath();
        WFImage inputImage = RessourceManager.getImage(filename);
        if (inputImage.getImageWidth() < 16 || inputImage.getImageHeight() < 16 || !(inputImage instanceof SimpleImage)) {
          throw new Exception("Invalid image");
        }
        Prefs.getPrefs().setLastInputImageFile(file);

        AIPostDenoiserType postDenoiser = AIPostDenoiserFactory.getBestAvailableDenoiserType((AIPostDenoiserType) data.tinaAIPostDenoiserCmb.getSelectedItem());
        if(!AIPostDenoiserType.NONE.equals(postDenoiser)) {
          double blend = data.tinaOptiXDenoiserBlendField.getDoubleValue();
          SimpleImage denoisedImg = AIPostDenoiserFactory.getDenoiserInstance(postDenoiser).denoise((SimpleImage) inputImage, blend);
          String bufferName = file.getName();
          String fileExt = Tools.getFileExt(bufferName);
          if(fileExt!=null && fileExt.length()>0) {
            bufferName = bufferName.substring(0, bufferName.length() - fileExt.length() - 1);
          }
          bufferName += "_"+postDenoiser.toString();
          if(AIPostDenoiserType.OPTIX.equals(postDenoiser) && blend > MathLib.EPSILON) {
            bufferName+="_"+Tools.doubleToString(blend);
          }
          owner.mainController.addImage(denoisedImg, bufferName);
        }
      }
      catch (Throwable ex) {
        owner.errorHandler.handleError(ex);
      }
    }
  }

  public void tinaAIDenoiserOnlyForCPUCBx_changed() {
    if (!isNoRefresh()) {
      Flame flame = getCurrFlame();
      if (flame != null) {
        owner.saveUndoPoint();
        flame.setPostDenoiserOnlyForCpuRender(data.tinaAIDenoiserOnlyForCPUCBx.isSelected());
      }
    }
  }

}
