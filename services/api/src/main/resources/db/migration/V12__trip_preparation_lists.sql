CREATE TABLE family_trip_preparation_lists (
    trip_id     BIGINT NOT NULL REFERENCES family_trips(id) ON DELETE CASCADE,
    list_id     BIGINT NOT NULL REFERENCES family_lists(id) ON DELETE CASCADE,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (trip_id, list_id),
    CONSTRAINT uq_trip_preparation_list UNIQUE (list_id)
);

CREATE INDEX idx_trip_preparation_lists_trip
    ON family_trip_preparation_lists(trip_id, created_at, list_id);
