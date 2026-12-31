package com.tmonegier.runningtracker.run;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

/** One kilometre of a run, or less for the last one. */
record Split(@NotNull @PositiveOrZero Double distanceM, @NotNull @PositiveOrZero Long durationMs) {
}
