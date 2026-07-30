CREATE TABLE family_trips (
    id                  BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    family_id           BIGINT NOT NULL REFERENCES families(id),
    title               TEXT NOT NULL,
    destination         TEXT NOT NULL,
    start_date          DATE NOT NULL,
    end_date            DATE NOT NULL,
    status              TEXT NOT NULL DEFAULT 'active',
    notes               TEXT,
    sensitivity_level   TEXT NOT NULL DEFAULT 'normal',
    completed_at        TIMESTAMPTZ,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT chk_family_trips_title_present CHECK (length(btrim(title)) > 0),
    CONSTRAINT chk_family_trips_title_length CHECK (char_length(title) <= 120),
    CONSTRAINT chk_family_trips_destination_present CHECK (length(btrim(destination)) > 0),
    CONSTRAINT chk_family_trips_destination_length CHECK (char_length(destination) <= 200),
    CONSTRAINT chk_family_trips_dates CHECK (
        end_date >= start_date AND end_date - start_date <= 89
    ),
    CONSTRAINT chk_family_trips_status CHECK (
        status IN ('active', 'completed', 'archived')
    ),
    CONSTRAINT chk_family_trips_notes_length CHECK (
        notes IS NULL OR char_length(notes) <= 4000
    ),
    CONSTRAINT chk_family_trips_sensitivity CHECK (
        sensitivity_level IN ('normal', 'private', 'sensitive')
    )
);

CREATE INDEX idx_family_trips_family_status_dates
    ON family_trips(family_id, status, start_date, end_date);

CREATE TABLE family_trip_members (
    trip_id     BIGINT NOT NULL REFERENCES family_trips(id) ON DELETE CASCADE,
    member_id   BIGINT NOT NULL REFERENCES family_members(id),
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (trip_id, member_id)
);

CREATE INDEX idx_family_trip_members_member
    ON family_trip_members(member_id, trip_id);

CREATE TABLE family_trip_itinerary_items (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    trip_id     BIGINT NOT NULL REFERENCES family_trips(id) ON DELETE CASCADE,
    item_date   DATE NOT NULL,
    start_time  TIME,
    end_time    TIME,
    position    INTEGER NOT NULL,
    title       TEXT NOT NULL,
    location    TEXT,
    notes       TEXT,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT chk_trip_itinerary_position CHECK (position >= 0),
    CONSTRAINT chk_trip_itinerary_title_present CHECK (length(btrim(title)) > 0),
    CONSTRAINT chk_trip_itinerary_title_length CHECK (char_length(title) <= 160),
    CONSTRAINT chk_trip_itinerary_location_length CHECK (
        location IS NULL OR char_length(location) <= 240
    ),
    CONSTRAINT chk_trip_itinerary_notes_length CHECK (
        notes IS NULL OR char_length(notes) <= 2000
    ),
    CONSTRAINT chk_trip_itinerary_times CHECK (
        (start_time IS NULL AND end_time IS NULL)
        OR (start_time IS NOT NULL AND (end_time IS NULL OR end_time > start_time))
    ),
    CONSTRAINT uq_trip_itinerary_position UNIQUE (trip_id, position)
);

CREATE INDEX idx_trip_itinerary_trip_date_time
    ON family_trip_itinerary_items(trip_id, item_date, start_time, position);
