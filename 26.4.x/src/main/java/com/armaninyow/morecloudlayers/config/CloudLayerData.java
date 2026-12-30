package com.armaninyow.morecloudlayers.config;

public record CloudLayerData(int index, float speedMultiplier, float sizeMultiplier, float alpha, int thickness, long topBumpSeed, long bottomBumpSeed, long cullSeed) {
}