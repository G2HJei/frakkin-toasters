-- The games not finished pass the rolls with toggles of their own too (V46), as the recommended toggles do: every seat
-- of a lobby or a running game, a person's as a bot's, gets them on top of its own toggles. A lobby's seats copied their
-- user's defaults when he joined, so the game would start without them. The finished games keep theirs.
UPDATE participant p
SET auto_pass = p.auto_pass || '{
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
}'::jsonb
FROM game_bundle g
WHERE g.id = p.game_bundle_id
  AND g.status <> 'FINISHED';
