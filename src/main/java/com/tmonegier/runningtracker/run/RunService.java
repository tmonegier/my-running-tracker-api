package com.tmonegier.runningtracker.run;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.ErrorResponseException;
import org.springframework.web.server.ResponseStatusException;

@Service
class RunService {

	private final RunRepository runs;

	RunService(RunRepository runs) {
		this.runs = runs;
	}

	/**
	 * Stores points at the positions from {@code fromSeq} on. Sending a batch again is safe.
	 * A batch that would leave a hole is refused, so a lost batch cannot go unnoticed.
	 */
	@Transactional
	Run addPoints(UUID id, UUID userId, int fromSeq, List<TrackPoint> points) {
		Run run = lock(id, userId);
		if (run.status() == Run.Status.FINISHED) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "This run is finished.");
		}
		if (fromSeq > run.pointCount()) {
			throw missingPoints(run);
		}
		runs.savePoints(id, fromSeq, points);
		int end = fromSeq + points.size();
		// A late copy of an old batch must not turn the progress back.
		if (end >= run.pointCount()) {
			TrackPoint last = points.getLast();
			runs.updateProgress(id, end, last.t(), last.d());
		}
		return get(id, userId);
	}

	/** Finishing again replaces the summary, so a client can safely retry. */
	@Transactional
	Run finish(UUID id, UUID userId, RunController.FinishRequest request) {
		Run run = lock(id, userId);
		if (request.pointCount() > run.pointCount()) {
			throw missingPoints(run);
		}
		runs.deletePointsFrom(id, request.pointCount());
		runs.replaceSplits(id, request.splits());
		runs.finish(id, request.pointCount(), request.durationMs(), request.distanceM(), request.bestKmMs(),
				request.hasGap());
		return get(id, userId);
	}

	/** The run of another user counts as not found. */
	Run get(UUID id, UUID userId) {
		return runs.find(id, userId).orElseThrow(RunService::notFound);
	}

	private Run lock(UUID id, UUID userId) {
		return runs.findAndLock(id, userId).orElseThrow(RunService::notFound);
	}

	static ResponseStatusException notFound() {
		return new ResponseStatusException(HttpStatus.NOT_FOUND, "No such run.");
	}

	private static ErrorResponseException missingPoints(Run run) {
		ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,
				"Points are missing: send them from position " + run.pointCount() + ".");
		problem.setProperty("pointCount", run.pointCount());
		return new ErrorResponseException(HttpStatus.CONFLICT, problem, null);
	}

}
