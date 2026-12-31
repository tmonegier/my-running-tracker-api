package com.tmonegier.runningtracker.run;

import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

/**
 * A GPS point, with the same short keys as in the app.
 *
 * @param t active running time in ms when the point was taken
 * @param d total distance in metres up to this point
 * @param brk true if not joined to the previous point, after a pause; otherwise absent
 * @param gap true if GPS was silent before this point; otherwise absent
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
record TrackPoint(@NotNull @DecimalMin("-90") @DecimalMax("90") Double lat,
		@NotNull @DecimalMin("-180") @DecimalMax("180") Double lng, @NotNull @PositiveOrZero Long t,
		@NotNull @PositiveOrZero Double d, Boolean brk, Boolean gap) {
}
