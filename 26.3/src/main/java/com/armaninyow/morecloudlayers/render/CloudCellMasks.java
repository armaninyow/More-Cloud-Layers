package com.armaninyow.morecloudlayers.render;

import com.armaninyow.morecloudlayers.MoreCloudLayers;
import net.minecraft.client.renderer.CloudRenderer;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Arrays;

public final class CloudCellMasks {
	private static final int NORTH = 0;
	private static final int EAST = 1;
	private static final int SOUTH = 2;
	private static final int WEST = 3;

	private static boolean initialized;
	private static boolean flagsUsable;
	private static boolean calibrated;
	private static long emptyCell = 0L;
	private static final long[] dirMask = new long[4];
	private static final boolean[] setMeansEmpty = new boolean[4];
	private static int dyNorth = -1;
	private static int dxEast = 1;

	private CloudCellMasks() {
	}

	public static synchronized long emptyCell() {
		init();
		return emptyCell;
	}

	public static synchronized boolean[] selectSubset(long[] cells, int width, int height, long seed, int coveragePercent) {
		init();
		boolean[] selected = new boolean[cells.length];

		if (coveragePercent >= 100) {
			for (int i = 0; i < cells.length; i++) {
				selected[i] = cells[i] != emptyCell;
			}
			return selected;
		}

		float[] noise = new float[cells.length];
		float[] values = new float[cells.length];
		int count = 0;
		for (int y = 0; y < height; y++) {
			for (int x = 0; x < width; x++) {
				int i = x + y * width;
				noise[i] = fbm(x, y, width, height, seed);
				if (cells[i] != emptyCell) {
					values[count++] = noise[i];
				}
			}
		}

		if (count == 0) {
			return selected;
		}

		Arrays.sort(values, 0, count);
		int keep = Math.round(count * (coveragePercent / 100.0F));
		float threshold = keep >= count ? Float.POSITIVE_INFINITY : values[Math.max(0, keep)];

		for (int i = 0; i < cells.length; i++) {
			selected[i] = cells[i] != emptyCell && noise[i] < threshold;
		}
		return selected;
	}

	public static void keepNoiseSubset(long[] cells, int width, int height, long seed, int coveragePercent) {
		if (coveragePercent >= 100) {
			return;
		}
		boolean[] selected = selectSubset(cells, width, height, seed, coveragePercent);
		long empty = emptyCell();
		for (int i = 0; i < cells.length; i++) {
			if (!selected[i]) {
				cells[i] = empty;
			}
		}
	}

	public static synchronized CloudRenderer.TextureData finish(CloudRenderer.TextureData original, long[] cells) {
		init();
		int width = original.width();
		int height = original.height();

		if (flagsUsable && !calibrated) {
			calibrate(original);
		}
		if (flagsUsable && calibrated) {
			cells = rebuildFlags(cells, width, height, dyNorth, dxEast, null, 0);
		}
		return new CloudRenderer.TextureData(cells, width, height);
	}

	public static synchronized CloudRenderer.TextureData finishGroup(
		CloudRenderer.TextureData original,
		long[] culled,
		boolean[] top,
		boolean[] bottom,
		int group
	) {
		init();
		int width = original.width();
		int height = original.height();

		byte[] groups = new byte[culled.length];
		long[] mine = new long[culled.length];
		Arrays.fill(mine, emptyCell);
		for (int i = 0; i < culled.length; i++) {
			if (culled[i] == emptyCell) {
				groups[i] = -1;
				continue;
			}
			int g = (top[i] ? 1 : 0) | (bottom[i] ? 2 : 0);
			groups[i] = (byte) g;
			if (g == group) {
				mine[i] = culled[i];
			}
		}

		if (flagsUsable && !calibrated) {
			calibrate(original);
		}
		if (flagsUsable && calibrated) {
			mine = rebuildFlags(mine, width, height, dyNorth, dxEast, groups, group);
		}
		return new CloudRenderer.TextureData(mine, width, height);
	}

	private static void init() {
		if (initialized) {
			return;
		}
		initialized = true;

		try {
			Class<CloudRenderer> type = CloudRenderer.class;

			try {
				Field empty = type.getDeclaredField("EMPTY_CELL");
				empty.setAccessible(true);
				emptyCell = empty.getLong(null);
			} catch (ReflectiveOperationException ignored) {
				emptyCell = 0L;
			}

			Method pack = type.getDeclaredMethod("packCellData", int.class, boolean.class, boolean.class, boolean.class, boolean.class);
			pack.setAccessible(true);

			String[] names = {"isNorthEmpty", "isEastEmpty", "isSouthEmpty", "isWestEmpty"};
			Method[] checks = new Method[4];
			for (int d = 0; d < 4; d++) {
				checks[d] = type.getDeclaredMethod(names[d], long.class);
				checks[d].setAccessible(true);
			}

			long base = (Long) pack.invoke(null, 0, false, false, false, false);
			boolean[] assigned = new boolean[4];

			for (int p = 0; p < 4; p++) {
				boolean[] a = new boolean[4];
				a[p] = true;
				long probe = (Long) pack.invoke(null, 0, a[0], a[1], a[2], a[3]);
				long diff = base ^ probe;

				for (int d = 0; d < 4; d++) {
					boolean before = (Boolean) checks[d].invoke(null, base);
					boolean after = (Boolean) checks[d].invoke(null, probe);
					if (before != after && diff != 0L) {
						dirMask[d] = diff;
						setMeansEmpty[d] = after;
						assigned[d] = true;
					}
				}
			}

			flagsUsable = assigned[NORTH] && assigned[EAST] && assigned[SOUTH] && assigned[WEST];
			if (!flagsUsable) {
				MoreCloudLayers.LOGGER.warn("Could not probe cloud cell flag layout; bump/cull walls disabled");
			}
		} catch (ReflectiveOperationException | RuntimeException e) {
			flagsUsable = false;
			MoreCloudLayers.LOGGER.warn("Could not access cloud cell helpers; bump/cull walls disabled", e);
		}
	}

	private static void calibrate(CloudRenderer.TextureData original) {
		long[] cells = original.cells();
		int width = original.width();
		int height = original.height();

		int nonEmpty = 0;
		for (long cell : cells) {
			if (cell != emptyCell) {
				nonEmpty++;
			}
		}
		if (nonEmpty == 0) {
			return;
		}

		int bestMismatch = Integer.MAX_VALUE;
		int bestDy = -1;
		int bestDx = 1;

		for (int dy : new int[]{-1, 1}) {
			for (int dx : new int[]{1, -1}) {
				long[] rebuilt = rebuildFlags(cells, width, height, dy, dx, null, 0);
				int mismatch = 0;
				for (int i = 0; i < cells.length; i++) {
					if (rebuilt[i] != cells[i]) {
						mismatch++;
					}
				}
				if (mismatch < bestMismatch) {
					bestMismatch = mismatch;
					bestDy = dy;
					bestDx = dx;
				}
			}
		}

		if (bestMismatch <= Math.max(1, nonEmpty / 200)) {
			dyNorth = bestDy;
			dxEast = bestDx;
			calibrated = true;
		} else {
			flagsUsable = false;
			MoreCloudLayers.LOGGER.warn("Cloud cell flags did not match expectations ({} mismatches); bump/cull walls disabled", bestMismatch);
		}
	}

	private static long[] rebuildFlags(long[] cells, int width, int height, int dyNorth, int dxEast, byte[] groups, int selfGroup) {
		long[] out = cells.clone();

		for (int y = 0; y < height; y++) {
			for (int x = 0; x < width; x++) {
				int i = x + y * width;
				long cell = cells[i];
				if (cell == emptyCell) {
					continue;
				}

				for (int d = 0; d < 4; d++) {
					int nx = x;
					int ny = y;
					switch (d) {
						case NORTH -> ny = y + dyNorth;
						case EAST -> nx = x + dxEast;
						case SOUTH -> ny = y - dyNorth;
						default -> nx = x - dxEast;
					}
					nx = Math.floorMod(nx, width);
					ny = Math.floorMod(ny, height);

					int ni = nx + ny * width;
					boolean needsWall;
					if (groups == null) {
						needsWall = cells[ni] == emptyCell;
					} else {
						int neighbourGroup = groups[ni];
						needsWall = neighbourGroup < 0 || (neighbourGroup & selfGroup) != selfGroup;
					}
					boolean setBits = needsWall == setMeansEmpty[d];
					cell = setBits ? (cell | dirMask[d]) : (cell & ~dirMask[d]);
				}
				out[i] = cell;
			}
		}
		return out;
	}

	private static float fbm(int x, int y, int width, int height, long seed) {
		return 0.65F * lattice(x, y, width, height, 8, seed)
			+ 0.35F * lattice(x, y, width, height, 4, seed ^ 0x5DEECE66DL);
	}

	private static float lattice(int x, int y, int width, int height, int step, long seed) {
		int gw = Math.max(1, width / step);
		int gh = Math.max(1, height / step);

		float fx = (float) x / step;
		float fy = (float) y / step;
		int x0 = (int) Math.floor(fx);
		int y0 = (int) Math.floor(fy);
		float tx = smooth(fx - x0);
		float ty = smooth(fy - y0);

		int xa = Math.floorMod(x0, gw);
		int xb = Math.floorMod(x0 + 1, gw);
		int ya = Math.floorMod(y0, gh);
		int yb = Math.floorMod(y0 + 1, gh);

		float top = lerp(hash(xa, ya, seed), hash(xb, ya, seed), tx);
		float bottom = lerp(hash(xa, yb, seed), hash(xb, yb, seed), tx);
		return lerp(top, bottom, ty);
	}

	private static float smooth(float t) {
		return t * t * (3.0F - 2.0F * t);
	}

	private static float lerp(float a, float b, float t) {
		return a + (b - a) * t;
	}

	private static float hash(int x, int y, long seed) {
		long h = seed + x * 0x9E3779B97F4A7C15L + y * 0xC2B2AE3D27D4EB4FL;
		h ^= h >>> 33;
		h *= 0xFF51AFD7ED558CCDL;
		h ^= h >>> 33;
		h *= 0xC4CEB9FE1A85EC53L;
		h ^= h >>> 33;
		return (h >>> 40) / (float) (1 << 24);
	}
}