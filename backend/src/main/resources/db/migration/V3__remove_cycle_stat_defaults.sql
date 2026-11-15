-- Keep any existing values intact but stop assigning population/bleeding defaults to new profiles.
ALTER TABLE health_profile ALTER COLUMN average_cycle_length DROP DEFAULT;
ALTER TABLE health_profile ALTER COLUMN average_period_length DROP DEFAULT;
