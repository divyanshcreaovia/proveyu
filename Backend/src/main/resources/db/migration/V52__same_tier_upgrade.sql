-- Placement policy (TIER_UPGRADE): optionally let a placed student apply to a drive of the SAME tier when its CTC is at least this
-- many percent above their best offer. NULL = off, which is how every college behaves until its TPO turns it on.
ALTER TABLE college_profiles ADD COLUMN same_tier_min_hike_percent DECIMAL(5,2) NULL AFTER upgrade_min_hike_percent;
