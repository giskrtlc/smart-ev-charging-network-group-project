-- Database level guarantee against double booking, even with concurrent requests.
CREATE EXTENSION IF NOT EXISTS btree_gist;

ALTER TABLE reservations
    ADD CONSTRAINT ex_reservation_overlap
    EXCLUDE USING gist (
        charging_point_id WITH =,
        tstzrange(start_time, end_time, '[)') WITH &&
    )
    WHERE (status IN ('PENDING', 'CONFIRMED'));
