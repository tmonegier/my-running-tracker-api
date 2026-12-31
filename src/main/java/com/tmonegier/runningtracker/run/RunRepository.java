package com.tmonegier.runningtracker.run;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.IntStream;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class RunRepository {

	private final JdbcClient db;

	private final JdbcTemplate batch;

	RunRepository(JdbcClient db, JdbcTemplate batch) {
		this.db = db;
		this.batch = batch;
	}

	/** Returns false, and changes nothing, if a run with this id exists. */
	boolean insert(UUID id, UUID userId, Instant startedAt) {
		return db.sql("INSERT INTO run (id, user_id, started_at) VALUES (?, ?, ?) ON CONFLICT (id) DO NOTHING")
			.params(id, userId, OffsetDateTime.ofInstant(startedAt, ZoneOffset.UTC))
			.update() == 1;
	}

	/** Gives a run without an owner to this user. */
	void claim(UUID id, UUID userId) {
		db.sql("UPDATE run SET user_id = ? WHERE id = ? AND user_id IS NULL").params(userId, id).update();
	}

	Optional<Run> find(UUID id, UUID userId) {
		return db.sql("SELECT * FROM run WHERE id = ? AND user_id = ?").params(id, userId).query(RunRepository::toRun).optional();
	}

	/** Makes other writers of this run wait until the end of the transaction. */
	Optional<Run> findAndLock(UUID id, UUID userId) {
		return db.sql("SELECT * FROM run WHERE id = ? AND user_id = ? FOR UPDATE")
			.params(id, userId)
			.query(RunRepository::toRun)
			.optional();
	}

	/** Newest first. */
	List<Run> findPage(UUID userId, int limit, int offset) {
		return db.sql("SELECT * FROM run WHERE user_id = ? ORDER BY started_at DESC, id LIMIT ? OFFSET ?")
			.params(userId, limit, offset)
			.query(RunRepository::toRun)
			.list();
	}

	long count(UUID userId) {
		return db.sql("SELECT count(*) FROM run WHERE user_id = ?").param(userId).query(Long.class).single();
	}

	/** Also deletes a run without an owner: see {@link #claim}. */
	boolean delete(UUID id, UUID userId) {
		return db.sql("DELETE FROM run WHERE id = ? AND (user_id = ? OR user_id IS NULL)").params(id, userId).update() == 1;
	}

	void updateProgress(UUID id, int pointCount, long durationMs, double distanceM) {
		db.sql("UPDATE run SET point_count = ?, duration_ms = ?, distance_m = ? WHERE id = ?")
			.params(pointCount, durationMs, distanceM, id)
			.update();
	}

	void finish(UUID id, int pointCount, long durationMs, double distanceM, Long bestKmMs, boolean hasGap) {
		db.sql("""
				UPDATE run
				SET status = 'FINISHED', point_count = :pointCount, duration_ms = :durationMs,
				    distance_m = :distanceM, best_km_ms = :bestKmMs, has_gap = :hasGap
				WHERE id = :id
				""")
			.param("pointCount", pointCount)
			.param("durationMs", durationMs)
			.param("distanceM", distanceM)
			.param("bestKmMs", bestKmMs, java.sql.Types.BIGINT)
			.param("hasGap", hasGap)
			.param("id", id)
			.update();
	}

	/** Points already stored at the same positions are replaced. */
	void savePoints(UUID runId, int fromSeq, List<TrackPoint> points) {
		batch.batchUpdate("""
				INSERT INTO track_point (run_id, seq, lat, lng, active_ms, distance_m, is_break, is_gap)
				VALUES (?, ?, ?, ?, ?, ?, ?, ?)
				ON CONFLICT (run_id, seq) DO UPDATE
				SET lat = excluded.lat, lng = excluded.lng, active_ms = excluded.active_ms,
				    distance_m = excluded.distance_m, is_break = excluded.is_break, is_gap = excluded.is_gap
				""", IntStream.range(0, points.size()).mapToObj(i -> {
			TrackPoint p = points.get(i);
			return new Object[] { runId, fromSeq + i, p.lat(), p.lng(), p.t(), p.d(), Boolean.TRUE.equals(p.brk()),
					Boolean.TRUE.equals(p.gap()) };
		}).toList());
	}

	List<TrackPoint> findPoints(UUID runId, int fromSeq, int limit) {
		return db.sql("SELECT * FROM track_point WHERE run_id = ? AND seq >= ? ORDER BY seq LIMIT ?")
			.params(runId, fromSeq, limit)
			.query((rs, _) -> new TrackPoint(rs.getDouble("lat"), rs.getDouble("lng"), rs.getLong("active_ms"),
					rs.getDouble("distance_m"), rs.getBoolean("is_break") ? true : null,
					rs.getBoolean("is_gap") ? true : null))
			.list();
	}

	void deletePointsFrom(UUID runId, int seq) {
		db.sql("DELETE FROM track_point WHERE run_id = ? AND seq >= ?").params(runId, seq).update();
	}

	void replaceSplits(UUID runId, List<Split> splits) {
		db.sql("DELETE FROM run_split WHERE run_id = ?").param(runId).update();
		batch.batchUpdate("INSERT INTO run_split (run_id, seq, distance_m, duration_ms) VALUES (?, ?, ?, ?)",
				IntStream.range(0, splits.size())
					.mapToObj(i -> new Object[] { runId, i, splits.get(i).distanceM(), splits.get(i).durationMs() })
					.toList());
	}

	List<Split> findSplits(UUID runId) {
		return db.sql("SELECT * FROM run_split WHERE run_id = ? ORDER BY seq")
			.param(runId)
			.query((rs, _) -> new Split(rs.getDouble("distance_m"), rs.getLong("duration_ms")))
			.list();
	}

	private static Run toRun(ResultSet rs, int row) throws SQLException {
		return new Run(rs.getObject("id", UUID.class), Run.Status.valueOf(rs.getString("status")),
				rs.getObject("started_at", OffsetDateTime.class).toInstant(), rs.getLong("duration_ms"),
				rs.getDouble("distance_m"), rs.getObject("best_km_ms", Long.class), rs.getBoolean("has_gap"),
				rs.getInt("point_count"));
	}

}
