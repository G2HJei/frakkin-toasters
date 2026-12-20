-- Format 69 adds the New Caprica phase's board: its six locations (Location), its step (NewCapricaStep), its stacks of
-- civilian ships (ShipZone), NewCapricaFact and the sandbox's RelocateCivilianShipEvent. No type a stored journal holds
-- changes shape, so every journal of format 68 is one of format 69 too, and the games written in it move over instead
-- of being abandoned at the deploy.
UPDATE game_bundle
SET format_version = 69
WHERE format_version = 68;
