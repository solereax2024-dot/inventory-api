UPDATE giveaway_wheel_entries
SET prize_value = '300',
    updated_at = CURRENT_TIMESTAMP
WHERE prize_value = '100';
