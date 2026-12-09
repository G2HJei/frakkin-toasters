-- Every user's auto-pass defaults become the recommended ones (PassModes.RECOMMENDED, which AutoPassMigrationTest holds
-- this to): the cards and abilities of a roll passed on a raider's attack, an attack on a raider and the Cylon Fleet
-- board's placement, "Evasive Manoeuvres" passed when the attack missed, everything else asked. The games they are in
-- keep their own toggles. A user created later gets them from Users, which writes PassModes.RECOMMENDED itself: the
-- column's default stays none, as SQL can't follow a change of the Java.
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
}';
