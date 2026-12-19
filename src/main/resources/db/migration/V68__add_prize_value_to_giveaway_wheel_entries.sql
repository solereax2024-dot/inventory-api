ALTER TABLE giveaway_wheel_entries
    ADD COLUMN IF NOT EXISTS prize_value VARCHAR(30);

CREATE INDEX IF NOT EXISTS idx_giveaway_wheel_entries_prize_value
    ON giveaway_wheel_entries (prize_value, excluded_from_wheel, status);
