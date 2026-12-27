-- Format 87 lets the answer to the question for the interrupt cards use the player's ability on the die roll instead
-- (PlayInterruptCardEvent.ability, discard and result, which the answers of before leave out). A window that asks as this
-- runs still asks a player for the ability after his cards.
UPDATE game_bundle
SET format_version = 87
WHERE format_version = 86;
