-- API-07: Extensible JSON metadata columns without breaking existing schema.
ALTER TABLE athletes ADD COLUMN IF NOT EXISTS metadata_json TEXT;
ALTER TABLE arenas ADD COLUMN IF NOT EXISTS metadata_json TEXT;
ALTER TABLE real_events ADD COLUMN IF NOT EXISTS metadata_json TEXT;
ALTER TABLE user_event_cards ADD COLUMN IF NOT EXISTS metadata_json TEXT;

-- RNF-03: Query performance indexes for searches, filters, rankings and history (< 500ms p95).
CREATE INDEX IF NOT EXISTS idx_athletes_division ON athletes (division);
CREATE INDEX IF NOT EXISTS idx_athletes_status ON athletes (status);
CREATE INDEX IF NOT EXISTS idx_athletes_name ON athletes (name);
CREATE INDEX IF NOT EXISTS idx_athletes_ranking ON athletes (division, ranking_position);

CREATE INDEX IF NOT EXISTS idx_fight_records_athlete_date ON fight_records (athlete_id, event_date);
CREATE INDEX IF NOT EXISTS idx_ranking_entries_lookup ON ranking_entries (type, division, effective_date);
CREATE INDEX IF NOT EXISTS idx_real_events_date ON real_events (event_date);
CREATE INDEX IF NOT EXISTS idx_real_events_location ON real_events (country, city);
CREATE INDEX IF NOT EXISTS idx_arenas_location ON arenas (country, city);
