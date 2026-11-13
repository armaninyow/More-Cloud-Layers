package com.armaninyow.morecloudlayers.mixin;

import com.armaninyow.morecloudlayers.config.CloudConfigManager;
import com.armaninyow.morecloudlayers.config.CloudLayerData;
import com.armaninyow.morecloudlayers.config.ModConfig;
import com.armaninyow.morecloudlayers.render.CloudLayerAlphaAccessor;
import com.armaninyow.morecloudlayers.render.CloudLayerDirtyMarker;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.CloudRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.oit.OitRenderPassProvider;
import net.minecraft.client.renderer.oit.OitStage;
import net.minecraft.server.packs.resources.PreparableReloadListener;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

@Mixin(LevelRenderer.class)
public abstract class LevelRendererMixin implements CloudLayerDirtyMarker {

	@Unique
	private final Map<Integer, CloudRenderer> morecloudlayers$layerRenderers = new HashMap<>();

	@Unique
	private final Map<CloudRenderer, Float> morecloudlayers$layerCenters = new IdentityHashMap<>();

	@Unique
	private float morecloudlayers$camY = 0.0F;

	@Inject(method = "endFrame", at = @At("TAIL"))
	private void morecloudlayers$endFrameExtraLayers(CallbackInfo ci) {
		for (CloudRenderer renderer : morecloudlayers$layerRenderers.values()) {
			renderer.endFrame();
		}
	}

	@Unique
	@Override
	public void morecloudlayers$markLayersDirty() {
		for (CloudRenderer renderer : morecloudlayers$layerRenderers.values()) {
			morecloudlayers$loadTexture(renderer);
			renderer.markForRebuild();
		}
	}

	@Redirect(
		method = "prepareTranslucents",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/CloudRenderer;prepare(ILnet/minecraft/client/CloudStatus;FILnet/minecraft/world/phys/Vec3;JF)V"
		)
	)
	private void morecloudlayers$prepareExtraLayers(
		CloudRenderer self,
		int color,
		CloudStatus cloudStatus,
		float cloudHeight,
		int cloudRange,
		Vec3 camPos,
		long gameTime,
		float partialTick
	) {
		ModConfig config = CloudConfigManager.getInstance().getConfig();
		morecloudlayers$layerCenters.clear();
		morecloudlayers$camY = (float) camPos.y;

		if (!config.hideVanillaClouds) {
			self.prepare(color, cloudStatus, cloudHeight, cloudRange, camPos, gameTime, partialTick);
			morecloudlayers$layerCenters.put(self, cloudHeight + 2.0F);
		}

		if (cloudStatus == CloudStatus.OFF) {
			return;
		}

		for (CloudLayerData layer : CloudConfigManager.getInstance().getActiveLayers()) {
			float layerHeight;
			if (!config.hideVanillaClouds) {
				layerHeight = cloudHeight + layer.index() * (float) config.layerGap;
			} else if (config.layer1TakesOverVanilla) {
				layerHeight = cloudHeight + (layer.index() - 1) * (float) config.layerGap;
			} else {
				layerHeight = cloudHeight + 16.0F + (layer.index() - 1) * (float) config.layerGap;
			}
			long scaledGameTime = (long) (gameTime * layer.speedMultiplier());
			Vec3 offsetCamPos = camPos.add(384.0 * layer.index(), 0.0, 0.0);

			if (config.bumpMode == ModConfig.BumpMode.OFF) {
				morecloudlayers$prepareSlab(layer, -1, layer.thickness(), layerHeight, config, false, false,
					color, cloudStatus, cloudRange, offsetCamPos, scaledGameTime, partialTick);
				continue;
			}

			int bumpThickness = Math.max(1, Math.round(layer.thickness() * config.bumpThickness / 100.0F));
			boolean topEnabled = config.bumpMode == ModConfig.BumpMode.TOP || config.bumpMode == ModConfig.BumpMode.BOTH;
			boolean bottomEnabled = config.bumpMode == ModConfig.BumpMode.BOTTOM || config.bumpMode == ModConfig.BumpMode.BOTH;
			int fullGroup = (topEnabled ? 1 : 0) | (bottomEnabled ? 2 : 0);

			for (int group = 0; group < 4; group++) {
				if ((group & ~fullGroup) != 0) {
					continue;
				}
				if (config.bumpCoverage >= 100 && group != fullGroup) {
					continue;
				}

				int thickness = layer.thickness()
					+ ((group & 1) != 0 ? bumpThickness : 0)
					+ ((group & 2) != 0 ? bumpThickness : 0);
				float baseHeight = layerHeight - ((group & 2) != 0 ? bumpThickness : 0);

				morecloudlayers$prepareSlab(layer, group, thickness, baseHeight, config, topEnabled, bottomEnabled,
					color, cloudStatus, cloudRange, offsetCamPos, scaledGameTime, partialTick);
			}
		}
	}

	@Unique
	private void morecloudlayers$prepareSlab(
		CloudLayerData layer,
		int group,
		int thickness,
		float baseHeight,
		ModConfig config,
		boolean topEnabled,
		boolean bottomEnabled,
		int color,
		CloudStatus cloudStatus,
		int cloudRange,
		Vec3 offsetCamPos,
		long scaledGameTime,
		float partialTick
	) {
		int key = layer.index() * 4 + Math.max(group, 0);
		CloudRenderer renderer = morecloudlayers$layerRenderers.get(key);
		boolean isNew = renderer == null;
		if (isNew) {
			renderer = new CloudRenderer();
			morecloudlayers$layerRenderers.put(key, renderer);
		}

		CloudLayerAlphaAccessor accessor = (CloudLayerAlphaAccessor) renderer;
		accessor.morecloudlayers$setAlpha(layer.alpha());
		accessor.morecloudlayers$setSizeMultiplier(layer.sizeMultiplier());
		accessor.morecloudlayers$setThickness(thickness);

		boolean cullChanged = accessor.morecloudlayers$setCullMask(layer.cullSeed(), morecloudlayers$cullKeepPercent(config));
		boolean splitChanged = accessor.morecloudlayers$setBumpSplit(
			group, topEnabled, bottomEnabled, layer.topBumpSeed(), layer.bottomBumpSeed(), config.bumpCoverage
		);
		if (isNew || cullChanged || splitChanged) {
			morecloudlayers$loadTexture(renderer);
			renderer.markForRebuild();
		}

		morecloudlayers$layerCenters.put(renderer, baseHeight + thickness / 2.0F);
		renderer.prepare(color, cloudStatus, baseHeight, cloudRange, offsetCamPos, scaledGameTime, partialTick);
	}

	@Redirect(
		method = "executeClassicTransparency",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/CloudRenderer;render(Lnet/minecraft/client/CloudStatus;Lcom/mojang/renderpearl/api/commands/RenderPass;)V"
		)
	)
	private void morecloudlayers$renderExtraLayers(CloudRenderer self, CloudStatus cloudStatus, RenderPass pass) {
		if (cloudStatus == CloudStatus.OFF) {
			if (!CloudConfigManager.getInstance().getConfig().hideVanillaClouds) {
				self.render(cloudStatus, pass);
			}
			return;
		}

		for (CloudRenderer renderer : morecloudlayers$drawOrder()) {
			renderer.render(cloudStatus, pass);
		}
	}

	@Redirect(
		method = "executeOit",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/CloudRenderer;renderOit(Lnet/minecraft/client/CloudStatus;Lnet/minecraft/client/renderer/oit/OitStage;Lcom/mojang/renderpearl/api/textures/GpuTextureView;Lnet/minecraft/client/renderer/oit/OitRenderPassProvider$Parameters;)V"
		)
	)
	private void morecloudlayers$renderExtraLayersOit(
		CloudRenderer self,
		CloudStatus cloudStatus,
		OitStage stage,
		GpuTextureView depthView,
		OitRenderPassProvider.Parameters parameters
	) {
		if (cloudStatus == CloudStatus.OFF) {
			if (!CloudConfigManager.getInstance().getConfig().hideVanillaClouds) {
				self.renderOit(cloudStatus, stage, depthView, parameters);
			}
			return;
		}

		for (CloudRenderer renderer : morecloudlayers$drawOrder()) {
			renderer.renderOit(cloudStatus, stage, depthView, parameters);
		}
	}

	@Unique
	private List<CloudRenderer> morecloudlayers$drawOrder() {
		List<CloudRenderer> order = new ArrayList<>(morecloudlayers$layerCenters.keySet());
		order.sort(Comparator.comparingDouble(
			(CloudRenderer r) -> -Math.abs(morecloudlayers$camY - morecloudlayers$layerCenters.get(r))
		));
		return order;
	}

	@Unique
	private static int morecloudlayers$cullKeepPercent(ModConfig config) {
		return config.layerCullingEnabled ? config.layerCullingPercent : 100;
	}

	@Unique
	private void morecloudlayers$loadTexture(CloudRenderer renderer) {
		PreparableReloadListener.PreparationBarrier barrier = new PreparableReloadListener.PreparationBarrier() {
			@Override
			public <T> CompletableFuture<T> wait(T data) {
				return CompletableFuture.completedFuture(data);
			}
		};

		PreparableReloadListener.SharedState sharedState = new PreparableReloadListener.SharedState(Minecraft.getInstance().getResourceManager());

		renderer.reload(sharedState, Runnable::run, barrier, Runnable::run);
	}
}