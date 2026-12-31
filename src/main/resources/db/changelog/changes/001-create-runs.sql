--liquibase formatted sql

--changeset tmonegier:001-create-run
CREATE TABLE run (
    id          uuid PRIMARY KEY,
    status      text NOT NULL DEFAULT 'ONGOING' CHECK (status IN ('ONGOING', 'FINISHED')),
    started_at  timestamptz NOT NULL,
    duration_ms bigint NOT NULL DEFAULT 0 CHECK (duration_ms >= 0),
    distance_m  double precision NOT NULL DEFAULT 0 CHECK (distance_m >= 0),
    best_km_ms  bigint CHECK (best_km_ms >= 0),
    has_gap     boolean NOT NULL DEFAULT false,
    point_count integer NOT NULL DEFAULT 0 CHECK (point_count >= 0)
);
CREATE INDEX run_started_at_idx ON run (started_at DESC, id);
COMMENT ON COLUMN run.duration_ms IS 'Active time, pauses excluded';
COMMENT ON COLUMN run.best_km_ms IS 'Fastest continuous kilometre, null under 1 km';
--rollback DROP TABLE run;

--changeset tmonegier:001-create-track-point
CREATE TABLE track_point (
    run_id     uuid NOT NULL REFERENCES run (id) ON DELETE CASCADE,
    seq        integer NOT NULL CHECK (seq >= 0),
    lat        double precision NOT NULL CHECK (lat BETWEEN -90 AND 90),
    lng        double precision NOT NULL CHECK (lng BETWEEN -180 AND 180),
    active_ms  bigint NOT NULL CHECK (active_ms >= 0),
    distance_m double precision NOT NULL CHECK (distance_m >= 0),
    is_break   boolean NOT NULL DEFAULT false,
    is_gap     boolean NOT NULL DEFAULT false,
    PRIMARY KEY (run_id, seq)
);
COMMENT ON COLUMN track_point.seq IS 'Position in the run, from 0 without holes';
COMMENT ON COLUMN track_point.active_ms IS 'Active time of the run at this point';
COMMENT ON COLUMN track_point.distance_m IS 'Total distance of the run up to this point';
COMMENT ON COLUMN track_point.is_break IS 'Not joined to the previous point, after a pause';
COMMENT ON COLUMN track_point.is_gap IS 'GPS was silent before this point';
--rollback DROP TABLE track_point;

--changeset tmonegier:001-create-run-split
CREATE TABLE run_split (
    run_id      uuid NOT NULL REFERENCES run (id) ON DELETE CASCADE,
    seq         integer NOT NULL CHECK (seq >= 0),
    distance_m  double precision NOT NULL CHECK (distance_m >= 0),
    duration_ms bigint NOT NULL CHECK (duration_ms >= 0),
    PRIMARY KEY (run_id, seq)
);
COMMENT ON TABLE run_split IS 'Each kilometre of a finished run; the last one can be shorter';
--rollback DROP TABLE run_split;
