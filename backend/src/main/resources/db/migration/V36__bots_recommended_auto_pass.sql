-- The bots pass what the recommended auto-pass toggles pass (PassModes.RECOMMENDED, which BotSeatsTest holds this to), as
-- a new user does: a bot answered every decision itself (V23). A seat copies its user's toggles (Participants.add), so
-- the bots' seats of the games already going get them too.
UPDATE app_user
SET auto_pass = '{
  "CharacterAbility:ECO_OFFICER|RollKind:ATTACK_ON_RAIDER": "PASS",
  "CharacterAbility:ECO_OFFICER|RollKind:CYLON_FLEET_PLACEMENT": "PASS",
  "CharacterAbility:ECO_OFFICER|RollKind:RAIDER_ATTACK": "PASS",
  "CharacterAbility:HOTSHOT|RollKind:ATTACK_ON_RAIDER": "PASS",
  "CharacterAbility:HOTSHOT|RollKind:CYLON_FLEET_PLACEMENT": "PASS",
  "CharacterAbility:HOTSHOT|RollKind:RAIDER_ATTACK": "PASS",
  "SkillCardType:CALCULATIONS|RollKind:ATTACK_ON_RAIDER": "PASS",
  "SkillCardType:CALCULATIONS|RollKind:CYLON_FLEET_PLACEMENT": "PASS",
  "SkillCardType:CALCULATIONS|RollKind:RAIDER_ATTACK": "PASS",
  "SkillCardType:EVASIVE_MANOEUVRES|MISSED": "PASS",
  "SkillCardType:STRATEGIC_PLANNING|RollKind:ATTACK_ON_RAIDER": "PASS",
  "SkillCardType:STRATEGIC_PLANNING|RollKind:CYLON_FLEET_PLACEMENT": "PASS",
  "SkillCardType:STRATEGIC_PLANNING|RollKind:RAIDER_ATTACK": "PASS"
}'
WHERE bot IS NOT NULL;

UPDATE participant p
SET auto_pass = u.auto_pass
FROM app_user u
WHERE u.id = p.user_id
  AND u.bot IS NOT NULL;
