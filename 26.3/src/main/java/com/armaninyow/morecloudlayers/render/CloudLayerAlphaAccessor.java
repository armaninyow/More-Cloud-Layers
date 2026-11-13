package com.armaninyow.morecloudlayers.render;

public interface CloudLayerAlphaAccessor {
	void morecloudlayers$setAlpha(float alpha);

	default void morecloudlayers$setSizeMultiplier(float sizeMultiplier) {
	}

	default void morecloudlayers$setThickness(float thicknessBlocks) {
	}

	default boolean morecloudlayers$setBumpSplit(int group, boolean topEnabled, boolean bottomEnabled,
		long topSeed, long bottomSeed, int coveragePercent) {
		return false;
	}

	default boolean morecloudlayers$setCullMask(long seed, int keepPercent) {
		return false;
	}
}