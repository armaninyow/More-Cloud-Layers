package com.armaninyow.morecloudlayers.config;

public class ModConfig {
	public enum Mode {
		OFF,
		LINEAR,
		RANDOM
	}

	public enum ThicknessMode {
		ON,
		RANDOM
	}

	public enum BumpMode {
		OFF,
		TOP,
		BOTTOM,
		BOTH
	}

	public int layerCount = 2;
	public int layerGap = 16;
	public ThicknessMode thicknessMode = ThicknessMode.ON;
	public int cloudThickness = 4;
	public Mode speedMode = Mode.OFF;
	public int speedDropPercent = 5;
	public Mode sizeMode = Mode.OFF;
	public int sizeDropPercent = 4;
	public boolean randomTransparency = true;

	public boolean randomLayerPositions = false;

	public boolean layerCullingEnabled = false;
	public int layerCullingPercent = 75;

	public boolean hideVanillaClouds = false;
	public boolean layer1TakesOverVanilla = false;

	public BumpMode bumpMode = BumpMode.OFF;
	public int bumpCoverage = 50;
	public int bumpThickness = 100;

	public ModConfig copy() {
		ModConfig c = new ModConfig();
		c.layerCount = this.layerCount;
		c.layerGap = this.layerGap;
		c.thicknessMode = this.thicknessMode;
		c.cloudThickness = this.cloudThickness;
		c.speedMode = this.speedMode;
		c.speedDropPercent = this.speedDropPercent;
		c.sizeMode = this.sizeMode;
		c.sizeDropPercent = this.sizeDropPercent;
		c.randomTransparency = this.randomTransparency;
		c.randomLayerPositions = this.randomLayerPositions;
		c.layerCullingEnabled = this.layerCullingEnabled;
		c.layerCullingPercent = this.layerCullingPercent;
		c.hideVanillaClouds = this.hideVanillaClouds;
		c.layer1TakesOverVanilla = this.layer1TakesOverVanilla;
		c.bumpMode = this.bumpMode;
		c.bumpCoverage = this.bumpCoverage;
		c.bumpThickness = this.bumpThickness;
		return c;
	}
}