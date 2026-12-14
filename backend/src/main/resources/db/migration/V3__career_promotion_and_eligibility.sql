-- API-11: Full career fight history (UFC + DWCS + other promotions)
ALTER TABLE fight_records ADD COLUMN IF NOT EXISTS promotion VARCHAR(120);
ALTER TABLE fight_records ADD COLUMN IF NOT EXISTS contender_series BOOLEAN;

CREATE INDEX IF NOT EXISTS idx_fight_records_ufc_dwcs
    ON fight_records (athlete_id, is_ufc_fight, contender_series);
