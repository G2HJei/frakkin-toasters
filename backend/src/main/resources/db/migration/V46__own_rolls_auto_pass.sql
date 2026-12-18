-- "Launch Scout", "Main Batteries", "Pegasus CIC" and "Basestar Bridge" roll apart from any other roll now, with toggles
-- of their own (PassToggles.OWN_ROLLS), which the recommended toggles pass (PassModes.RECOMMENDED, which
-- AutoPassMigrationTest holds this to). Every user's defaults pass them, the bots' included, and so do the bots' seats,
-- which play by their user's (V36). A person's games keep their own toggles: his defaults reach the games he joins later.
UPDATE app_user
SET auto_pass = auto_pass || '{
  "CharacterAbility:ECO_OFFICER|Location:BASESTAR_BRIDGE": "PASS",
  "CharacterAbility:ECO_OFFICER|Location:MAIN_BATTERIES": "PASS",
  "CharacterAbility:ECO_OFFICER|Location:PEGASUS_CIC": "PASS",
  "CharacterAbility:ECO_OFFICER|SkillCardType:LAUNCH_SCOUT": "PASS",
  "CharacterAbility:HOTSHOT|Location:BASESTAR_BRIDGE": "PASS",
  "CharacterAbility:HOTSHOT|Location:MAIN_BATTERIES": "PASS",
  "CharacterAbility:HOTSHOT|Location:PEGASUS_CIC": "PASS",
  "CharacterAbility:HOTSHOT|SkillCardType:LAUNCH_SCOUT": "PASS",
  "SkillCardType:CALCULATIONS|Location:BASESTAR_BRIDGE": "PASS",
  "SkillCardType:CALCULATIONS|Location:MAIN_BATTERIES": "PASS",
  "SkillCardType:CALCULATIONS|Location:PEGASUS_CIC": "PASS",
  "SkillCardType:CALCULATIONS|SkillCardType:LAUNCH_SCOUT": "PASS",
  "SkillCardType:STRATEGIC_PLANNING|Location:BASESTAR_BRIDGE": "PASS",
  "SkillCardType:STRATEGIC_PLANNING|Location:MAIN_BATTERIES": "PASS",
  "SkillCardType:STRATEGIC_PLANNING|Location:PEGASUS_CIC": "PASS",
  "SkillCardType:STRATEGIC_PLANNING|SkillCardType:LAUNCH_SCOUT": "PASS"
}'::jsonb;

UPDATE participant p
SET auto_pass = u.auto_pass
FROM app_user u
WHERE u.id = p.user_id
  AND u.bot IS NOT NULL;
