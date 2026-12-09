-- The auto-pass toggles, by toggle ("SkillCardType:STRATEGIC_PLANNING": "PASS"): a user's defaults on his profile, and
-- each participant's own, which his row copies from the defaults when it is inserted. A change of the defaults leaves
-- the rows alone.
ALTER TABLE app_user
    ADD COLUMN auto_pass jsonb NOT NULL DEFAULT '{}';

ALTER TABLE participant
    ADD COLUMN auto_pass jsonb NOT NULL DEFAULT '{}';
