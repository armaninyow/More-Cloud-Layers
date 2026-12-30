package com.armaninyow.morecloudlayers.mixin;

import com.armaninyow.morecloudlayers.render.CloudCellMasks;
import com.armaninyow.morecloudlayers.render.CloudLayerAlphaAccessor;
import com.mojang.blaze3d.buffers.Std140Builder;
import net.minecraft.client.renderer.CloudRenderer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.profiling.ProfilerFiller;
import org.joml.Vector4f;
import org.joml.Vector4fc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Optional;

@Mixin(CloudRenderer.class)
public abstract class CloudRendererMixin implements CloudLayerAlphaAccessor {

	@Unique
	private static final String MCL$PREPARE =
		"prepare(ILnet/minecraft/client/CloudStatus;FILnet/minecraft/world/phys/Vec3;JF)V";

	@Unique
	private static final String MCL$PUT_VEC3 =
		"Lcom/mojang/blaze3d/buffers/Std140Builder;putVec3(FFF)Lcom/mojang/blaze3d/buffers/Std140Builder;";

	@Unique
	private float morecloudlayers$alpha = 1.0F;

	@Unique
	private float morecloudlayers$sizeMultiplier = 1.0F;

	@Unique
	private float morecloudlayers$thickness = 4.0F;

	@Unique
	private long morecloudlayers$cullSeed = 0L;

	@Unique
	private int morecloudlayers$cullKeepPercent = 100;

	@Unique
	private int morecloudlayers$bumpGroup = -1;

	@Unique
	private boolean morecloudlayers$bumpTopEnabled = false;

	@Unique
	private boolean morecloudlayers$bumpBottomEnabled = false;

	@Unique
	private long morecloudlayers$bumpTopSeed = 0L;

	@Unique
	private long morecloudlayers$bumpBottomSeed = 0L;

	@Unique
	private int morecloudlayers$bumpCoverage = 100;

	@Shadow
	private CloudRenderer.TextureData texture;

	@Override
	public void morecloudlayers$setAlpha(float alpha) {
		this.morecloudlayers$alpha = alpha;
	}

	@Override
	public void morecloudlayers$setSizeMultiplier(float sizeMultiplier) {
		this.morecloudlayers$sizeMultiplier = sizeMultiplier;
	}

	@Override
	public void morecloudlayers$setThickness(float thicknessBlocks) {
		this.morecloudlayers$thickness = thicknessBlocks;
	}

	@Override
	public boolean morecloudlayers$setCullMask(long seed, int keepPercent) {
		boolean changed = !(this.morecloudlayers$cullKeepPercent >= 100 && keepPercent >= 100)
			&& (this.morecloudlayers$cullKeepPercent != keepPercent || this.morecloudlayers$cullSeed != seed);
		this.morecloudlayers$cullSeed = seed;
		this.morecloudlayers$cullKeepPercent = keepPercent;
		return changed;
	}

	@Override
	public boolean morecloudlayers$setBumpSplit(int group, boolean topEnabled, boolean bottomEnabled,
		long topSeed, long bottomSeed, int coveragePercent) {
		boolean changed;
		if (group < 0 && this.morecloudlayers$bumpGroup < 0) {
			changed = false;
		} else {
			boolean seedsMatter = coveragePercent < 100;
			changed = this.morecloudlayers$bumpGroup != group
				|| this.morecloudlayers$bumpTopEnabled != topEnabled
				|| this.morecloudlayers$bumpBottomEnabled != bottomEnabled
				|| this.morecloudlayers$bumpCoverage != coveragePercent
				|| (seedsMatter && (this.morecloudlayers$bumpTopSeed != topSeed || this.morecloudlayers$bumpBottomSeed != bottomSeed));
		}

		this.morecloudlayers$bumpGroup = group;
		this.morecloudlayers$bumpTopEnabled = topEnabled;
		this.morecloudlayers$bumpBottomEnabled = bottomEnabled;
		this.morecloudlayers$bumpTopSeed = topSeed;
		this.morecloudlayers$bumpBottomSeed = bottomSeed;
		this.morecloudlayers$bumpCoverage = coveragePercent;
		return changed;
	}

	@Inject(
		method = "apply(Ljava/util/Optional;Lnet/minecraft/server/packs/resources/ResourceManager;Lnet/minecraft/util/profiling/ProfilerFiller;)V",
		at = @At("TAIL")
	)
	private void morecloudlayers$onApply(
		Optional<CloudRenderer.TextureData> preparations,
		ResourceManager manager,
		ProfilerFiller profiler,
		CallbackInfo ci
	) {
		if (this.texture == null) {
			return;
		}

		boolean cull = this.morecloudlayers$cullKeepPercent < 100;
		boolean split = this.morecloudlayers$bumpGroup >= 0;
		if (!cull && !split) {
			return;
		}

		CloudRenderer.TextureData original = this.texture;
		int width = original.width();
		int height = original.height();
		long[] cells = original.cells().clone();

		if (cull) {
			CloudCellMasks.keepNoiseSubset(cells, width, height,
				this.morecloudlayers$cullSeed, this.morecloudlayers$cullKeepPercent);
		}

		if (!split) {
			this.texture = CloudCellMasks.finish(original, cells);
			return;
		}

		boolean[] top = this.morecloudlayers$bumpTopEnabled
			? CloudCellMasks.selectSubset(cells, width, height, this.morecloudlayers$bumpTopSeed, this.morecloudlayers$bumpCoverage)
			: new boolean[cells.length];
		boolean[] bottom = this.morecloudlayers$bumpBottomEnabled
			? CloudCellMasks.selectSubset(cells, width, height, this.morecloudlayers$bumpBottomSeed, this.morecloudlayers$bumpCoverage)
			: new boolean[cells.length];

		this.texture = CloudCellMasks.finishGroup(original, cells, top, bottom, this.morecloudlayers$bumpGroup);
	}

	@Redirect(
		method = MCL$PREPARE,
		at = @At(
			value = "INVOKE",
			target = "Lcom/mojang/blaze3d/buffers/Std140Builder;putVec4(Lorg/joml/Vector4fc;)Lcom/mojang/blaze3d/buffers/Std140Builder;"
		)
	)
	private Std140Builder morecloudlayers$redirectPutVec4(Std140Builder builder, Vector4fc color) {
		return builder.putVec4(new Vector4f(color.x(), color.y(), color.z(), this.morecloudlayers$alpha));
	}

	@Redirect(method = MCL$PREPARE, at = @At(value = "INVOKE", target = MCL$PUT_VEC3, ordinal = 0))
	private Std140Builder morecloudlayers$redirectCloudOffset(Std140Builder builder, float x, float y, float z) {
		return builder.putVec3(x * this.morecloudlayers$sizeMultiplier, y, z * this.morecloudlayers$sizeMultiplier);
	}

	@Redirect(method = MCL$PREPARE, at = @At(value = "INVOKE", target = MCL$PUT_VEC3, ordinal = 1))
	private Std140Builder morecloudlayers$redirectCellSize(Std140Builder builder, float x, float y, float z) {
		return builder.putVec3(x * this.morecloudlayers$sizeMultiplier, y * (this.morecloudlayers$thickness / 4.0F), z * this.morecloudlayers$sizeMultiplier);
	}
}