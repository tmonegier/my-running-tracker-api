package com.tmonegier.runningtracker.run;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonUnwrapped;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/runs")
class RunController {

	private static final int MAX_BATCH = 5000;

	/** Far beyond any run, and low enough for positions never to overflow. */
	private static final int MAX_POINTS = 1_000_000;

	private final RunService service;

	private final RunRepository runs;

	RunController(RunService service, RunRepository runs) {
		this.service = service;
		this.runs = runs;
	}

	/** The client can choose the id, so that it can retry without creating a second run. */
	@PostMapping
	ResponseEntity<Run> create(@Valid @RequestBody CreateRequest request) {
		UUID id = request.id() != null ? request.id() : UUID.randomUUID();
		boolean created = runs.insert(id, request.startedAt());
		return ResponseEntity.status(created ? HttpStatus.CREATED : HttpStatus.OK).body(service.get(id));
	}

	@GetMapping
	History history(@RequestParam(defaultValue = "50") @Min(1) @Max(200) int limit,
			@RequestParam(defaultValue = "0") @Min(0) int offset) {
		return new History(runs.count(), runs.findPage(limit, offset));
	}

	@GetMapping("/{id}")
	RunDetail detail(@PathVariable UUID id) {
		return new RunDetail(service.get(id), runs.findSplits(id));
	}

	@DeleteMapping("/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void delete(@PathVariable UUID id) {
		if (!runs.delete(id)) {
			throw RunService.notFound();
		}
	}

	@PostMapping("/{id}/points")
	Run addPoints(@PathVariable UUID id, @Valid @RequestBody PointBatch batch) {
		return service.addPoints(id, batch.fromSeq(), batch.points());
	}

	/** To follow an ongoing run, ask again from the {@code nextSeq} of the previous answer. */
	@GetMapping("/{id}/points")
	PointPage points(@PathVariable UUID id, @RequestParam(defaultValue = "0") @Min(0) int fromSeq,
			@RequestParam(defaultValue = "1000") @Min(1) @Max(MAX_BATCH) int limit) {
		Run run = service.get(id);
		List<TrackPoint> points = runs.findPoints(id, fromSeq, limit);
		return new PointPage(run.status(), fromSeq, fromSeq + points.size(), run.pointCount(), points);
	}

	@PostMapping("/{id}/finish")
	RunDetail finish(@PathVariable UUID id, @Valid @RequestBody FinishRequest request) {
		return new RunDetail(service.finish(id, request), runs.findSplits(id));
	}

	record CreateRequest(UUID id, @NotNull Instant startedAt) {
	}

	record PointBatch(@NotNull @Min(0) @Max(MAX_POINTS) Integer fromSeq,
			@NotNull @Size(min = 1, max = MAX_BATCH) List<@NotNull @Valid TrackPoint> points) {
	}

	/** @param pointCount how many points the run has, so that missing ones are noticed */
	record FinishRequest(@NotNull @PositiveOrZero Integer pointCount, @NotNull @PositiveOrZero Long durationMs,
			@NotNull @PositiveOrZero Double distanceM, @PositiveOrZero Long bestKmMs, @NotNull Boolean hasGap,
			@NotNull @Size(max = 1000) List<@NotNull @Valid Split> splits) {
	}

	record History(long total, List<Run> runs) {
	}

	record RunDetail(@JsonUnwrapped Run run, List<Split> splits) {
	}

	record PointPage(Run.Status status, int fromSeq, int nextSeq, int pointCount, List<TrackPoint> points) {
	}

}
