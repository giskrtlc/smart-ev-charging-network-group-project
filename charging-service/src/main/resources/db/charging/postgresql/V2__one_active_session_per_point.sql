CREATE UNIQUE INDEX uk_active_session_per_point
    ON charging_sessions (charging_point_id)
    WHERE status = 'ACTIVE';
