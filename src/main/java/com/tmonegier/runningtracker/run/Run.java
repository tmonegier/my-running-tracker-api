package com.tmonegier.runningtracker.run;

import java.time.Instant;
import java.util.UUID;

/**
 * A run without its points. While it is ongoing, the duration and distance are those of
 * its latest point.
 *
 * @param durationMs active time, pauses excluded
 * @param bestKmMs fastest continuous kilometre, or null under 1 km
 * @param pointCount number of points stored, so also the position of the next one
 */
record Run(UUID id, Status status, Instant startedAt, long durationMs, double distanceM, Long bestKmMs, boolean hasGap,
		int pointCount) {

	enum Status {

		ONGOING, FINISHED

	}

}
