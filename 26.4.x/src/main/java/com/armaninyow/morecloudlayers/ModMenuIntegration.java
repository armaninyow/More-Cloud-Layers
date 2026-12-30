package com.armaninyow.morecloudlayers;

import com.armaninyow.morecloudlayers.config.CloudConfigManager;
import com.armaninyow.morecloudlayers.config.ModConfig;
import com.armaninyow.morecloudlayers.render.CloudLayerDirtyMarker;
import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;
import dev.isxander.yacl3.api.ConfigCategory;
import dev.isxander.yacl3.api.Option;
import dev.isxander.yacl3.api.OptionDescription;
import dev.isxander.yacl3.api.YetAnotherConfigLib;
import dev.isxander.yacl3.api.controller.EnumControllerBuilder;
import dev.isxander.yacl3.api.controller.IntegerSliderControllerBuilder;
import dev.isxander.yacl3.api.controller.TickBoxControllerBuilder;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

public class ModMenuIntegration implements ModMenuApi {
	@Override
	public ConfigScreenFactory<?> getModConfigScreenFactory() {
		return parent -> {
			ModConfig current = CloudConfigManager.getInstance().getConfig();
			ModConfig working = current.copy();

			Option<Integer> speedDropOption = Option.<Integer>createBuilder()
				.name(Component.translatable("morecloudlayers.config.speedDropPercent"))
				.description(OptionDescription.of(Component.translatable("morecloudlayers.config.speedDropPercent.tooltip")))
				.binding(5, () -> working.speedDropPercent, v -> working.speedDropPercent = v)
				.controller(opt -> IntegerSliderControllerBuilder.create(opt).range(1, 10).step(1))
				.available(current.speedMode == ModConfig.Mode.LINEAR)
				.build();

			Option<ModConfig.Mode> speedModeOption = Option.<ModConfig.Mode>createBuilder()
				.name(Component.translatable("morecloudlayers.config.speedMode"))
				.binding(ModConfig.Mode.OFF, () -> working.speedMode, v -> working.speedMode = v)
				.controller(opt -> EnumControllerBuilder.create(opt).enumClass(ModConfig.Mode.class))
				.listener((opt, value) -> speedDropOption.setAvailable(value == ModConfig.Mode.LINEAR))
				.build();

			Option<Integer> sizeDropOption = Option.<Integer>createBuilder()
				.name(Component.translatable("morecloudlayers.config.sizeDropPercent"))
				.description(OptionDescription.of(Component.translatable("morecloudlayers.config.sizeDropPercent.tooltip")))
				.binding(4, () -> working.sizeDropPercent, v -> working.sizeDropPercent = v)
				.controller(opt -> IntegerSliderControllerBuilder.create(opt).range(1, 10).step(1))
				.available(current.sizeMode == ModConfig.Mode.LINEAR)
				.build();

			Option<ModConfig.Mode> sizeModeOption = Option.<ModConfig.Mode>createBuilder()
				.name(Component.translatable("morecloudlayers.config.sizeMode"))
				.binding(ModConfig.Mode.OFF, () -> working.sizeMode, v -> working.sizeMode = v)
				.controller(opt -> EnumControllerBuilder.create(opt).enumClass(ModConfig.Mode.class))
				.listener((opt, value) -> sizeDropOption.setAvailable(value == ModConfig.Mode.LINEAR))
				.build();

			Option<Boolean> randomTransparencyOption = Option.<Boolean>createBuilder()
				.name(Component.translatable("morecloudlayers.config.randomTransparency"))
				.description(OptionDescription.of(Component.translatable("morecloudlayers.config.randomTransparency.tooltip")))
				.binding(true, () -> working.randomTransparency, v -> working.randomTransparency = v)
				.controller(TickBoxControllerBuilder::create)
				.build();

			Option<Boolean> randomLayerPositionsOption = Option.<Boolean>createBuilder()
				.name(Component.translatable("morecloudlayers.config.randomLayerPositions"))
				.description(OptionDescription.of(Component.translatable("morecloudlayers.config.randomLayerPositions.tooltip")))
				.binding(false, () -> working.randomLayerPositions, v -> working.randomLayerPositions = v)
				.controller(TickBoxControllerBuilder::create)
				.available(current.layerCount <= 7)
				.build();

			Option<Integer> layerCountOption = Option.<Integer>createBuilder()
				.name(Component.translatable("morecloudlayers.config.layerCount"))
				.description(OptionDescription.of(Component.translatable("morecloudlayers.config.layerCount.tooltip")))
				.binding(2, () -> working.layerCount, v -> working.layerCount = v)
				.controller(opt -> IntegerSliderControllerBuilder.create(opt).range(1, 8).step(1))
				.listener((opt, value) -> randomLayerPositionsOption.setAvailable(value <= 7))
				.build();

			Option<Integer> thicknessOption = Option.<Integer>createBuilder()
				.name(Component.translatable("morecloudlayers.config.cloudThickness"))
				.description(OptionDescription.of(Component.translatable("morecloudlayers.config.cloudThickness.tooltip")))
				.binding(4, () -> working.cloudThickness, v -> working.cloudThickness = v)
				.controller(opt -> IntegerSliderControllerBuilder.create(opt).range(2, 12).step(1))
				.available(current.thicknessMode != ModConfig.ThicknessMode.RANDOM)
				.build();

			Option<ModConfig.ThicknessMode> thicknessModeOption = Option.<ModConfig.ThicknessMode>createBuilder()
				.name(Component.translatable("morecloudlayers.config.thicknessMode"))
				.description(OptionDescription.of(Component.translatable("morecloudlayers.config.thicknessMode.tooltip")))
				.binding(ModConfig.ThicknessMode.ON, () -> working.thicknessMode, v -> working.thicknessMode = v)
				.controller(opt -> EnumControllerBuilder.create(opt).enumClass(ModConfig.ThicknessMode.class))
				.listener((opt, value) -> thicknessOption.setAvailable(value != ModConfig.ThicknessMode.RANDOM))
				.build();

			Option<Integer> layerGapOption = Option.<Integer>createBuilder()
				.name(Component.translatable("morecloudlayers.config.layerGap"))
				.description(OptionDescription.of(Component.translatable("morecloudlayers.config.layerGap.tooltip")))
				.binding(16, () -> working.layerGap, v -> working.layerGap = v)
				.controller(opt -> IntegerSliderControllerBuilder.create(opt).range(16, 64).step(1))
				.build();

			Option<Boolean> layer1TakesOverVanillaOption = Option.<Boolean>createBuilder()
				.name(Component.translatable("morecloudlayers.config.layer1TakesOverVanilla"))
				.description(OptionDescription.of(Component.translatable("morecloudlayers.config.layer1TakesOverVanilla.tooltip")))
				.binding(false, () -> working.layer1TakesOverVanilla, v -> working.layer1TakesOverVanilla = v)
				.controller(TickBoxControllerBuilder::create)
				.available(current.hideVanillaClouds)
				.build();

			Option<Boolean> hideVanillaCloudsOption = Option.<Boolean>createBuilder()
				.name(Component.translatable("morecloudlayers.config.hideVanillaClouds"))
				.description(OptionDescription.of(Component.translatable("morecloudlayers.config.hideVanillaClouds.tooltip")))
				.binding(false, () -> working.hideVanillaClouds, v -> working.hideVanillaClouds = v)
				.controller(TickBoxControllerBuilder::create)
				.listener((opt, value) -> layer1TakesOverVanillaOption.setAvailable(value))
				.build();

			Option<Integer> bumpThicknessOption = Option.<Integer>createBuilder()
				.name(Component.translatable("morecloudlayers.config.bumpThickness"))
				.description(OptionDescription.of(Component.translatable("morecloudlayers.config.bumpThickness.tooltip")))
				.binding(100, () -> working.bumpThickness, v -> working.bumpThickness = v)
				.controller(opt -> IntegerSliderControllerBuilder.create(opt).range(1, 100).step(1)
					.formatValue(v -> Component.literal(v + "%")))
				.available(current.bumpMode != ModConfig.BumpMode.OFF)
				.build();

			Option<Integer> bumpCoverageOption = Option.<Integer>createBuilder()
				.name(Component.translatable("morecloudlayers.config.bumpCoverage"))
				.description(OptionDescription.of(Component.translatable("morecloudlayers.config.bumpCoverage.tooltip")))
				.binding(50, () -> working.bumpCoverage, v -> working.bumpCoverage = v)
				.controller(opt -> IntegerSliderControllerBuilder.create(opt).range(1, 100).step(1)
					.formatValue(v -> Component.literal(v + "%")))
				.available(current.bumpMode != ModConfig.BumpMode.OFF)
				.build();

			Option<ModConfig.BumpMode> bumpModeOption = Option.<ModConfig.BumpMode>createBuilder()
				.name(Component.translatable("morecloudlayers.config.bumpMode"))
				.description(OptionDescription.of(Component.translatable("morecloudlayers.config.bumpMode.tooltip")))
				.binding(ModConfig.BumpMode.OFF, () -> working.bumpMode, v -> working.bumpMode = v)
				.controller(opt -> EnumControllerBuilder.create(opt).enumClass(ModConfig.BumpMode.class))
				.listener((opt, value) -> {
					boolean on = value != ModConfig.BumpMode.OFF;
					bumpCoverageOption.setAvailable(on);
					bumpThicknessOption.setAvailable(on);
				})
				.build();

			Option<Integer> layerCullingPercentOption = Option.<Integer>createBuilder()
				.name(Component.translatable("morecloudlayers.config.layerCullingPercent"))
				.description(OptionDescription.of(Component.translatable("morecloudlayers.config.layerCullingPercent.tooltip")))
				.binding(75, () -> working.layerCullingPercent, v -> working.layerCullingPercent = v)
				.controller(opt -> IntegerSliderControllerBuilder.create(opt).range(1, 99).step(1)
					.formatValue(v -> Component.literal(v + "%")))
				.available(current.layerCullingEnabled)
				.build();

			Option<Boolean> layerCullingEnabledOption = Option.<Boolean>createBuilder()
				.name(Component.translatable("morecloudlayers.config.layerCullingEnabled"))
				.description(OptionDescription.of(Component.translatable("morecloudlayers.config.layerCullingEnabled.tooltip")))
				.binding(false, () -> working.layerCullingEnabled, v -> working.layerCullingEnabled = v)
				.controller(TickBoxControllerBuilder::create)
				.listener((opt, value) -> layerCullingPercentOption.setAvailable(value))
				.build();

			YetAnotherConfigLib yacl = YetAnotherConfigLib.createBuilder()
				.title(Component.translatable("morecloudlayers.config.title"))
				.category(ConfigCategory.createBuilder()
					.name(Component.translatable("morecloudlayers.config.category.general"))
					.option(layerCountOption)
					.option(layerGapOption)
					.option(randomLayerPositionsOption)
					.option(speedModeOption)
					.option(speedDropOption)
					.option(sizeModeOption)
					.option(sizeDropOption)
					.option(randomTransparencyOption)
					.build())
				.category(ConfigCategory.createBuilder()
					.name(Component.translatable("morecloudlayers.config.category.others"))
					.option(hideVanillaCloudsOption)
					.option(layer1TakesOverVanillaOption)
					.option(thicknessModeOption)
					.option(thicknessOption)
					.option(bumpModeOption)
					.option(bumpCoverageOption)
					.option(bumpThicknessOption)
					.option(layerCullingEnabledOption)
					.option(layerCullingPercentOption)
					.build())
				.save(() -> {
					CloudConfigManager.getInstance().setConfig(working);
					if (Minecraft.getInstance().levelRenderer instanceof CloudLayerDirtyMarker marker) {
						marker.morecloudlayers$markLayersDirty();
					}
				})
				.build();

			return yacl.generateScreen(parent);
		};
	}
}