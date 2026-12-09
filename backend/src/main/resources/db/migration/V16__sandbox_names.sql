-- Every sandbox takes the name the frontend now gives one (frontend/src/labels/sandboxName.ts): its host's name, an
-- adjective and a noun picked at random per row ("Boyan's Greasy Toaster"), cut at the 60 characters of a sandbox's name.
UPDATE game_bundle g
SET name = left(u.name || '''s '
                    || (ARRAY ['Frakkin', 'Chrome', 'Resurrected', 'Sleeper', 'Jumping', 'Burning', 'Rogue', 'Hotshot',
                               'Drunken', 'Grizzled', 'Dying', 'Prophetic', 'Lost', 'Hidden', 'Final', 'Silent',
                               'Swarming', 'Nuked', 'Ragtag', 'Unruly', 'Refined', 'Rationed', 'Bootleg', 'Bluffing',
                               'Muddy', 'Locked', 'Airlocked', 'Treacherous', 'Mutinous', 'Paranoid', 'Cocky', 'Greasy',
                               'Blind', 'Spun-Up', 'Flickering', 'Hostile', 'Lucky', 'Ancient', 'Forgotten', 'Stoned',
                               'Ominous', 'Sacred', 'Crumbling', 'Occupied', 'Underground', 'Masked', 'Secret', 'Wayward',
                               'Decommissioned', 'Luxurious', 'Presidential', 'Overcrowded', 'Leaking', 'Precious', 'Last', 'Civilian',
                               'Damaged', 'Hard', 'Suicide', 'Wild', 'Loose', 'Infected', 'Downloaded', 'Shattered'])
                       [1 + floor(random() * 64)::int]
                    || ' '
                    || (ARRAY ['Toaster', 'Centurion', 'Skinjob', 'Agent', 'Battlestar', 'Caprica', 'Raptor', 'Viper',
                               'Colonel', 'Admiral', 'President', 'Pythia', 'Tribe', 'Earth', 'Five', 'Hybrid',
                               'Raider', 'Colony', 'Fleet', 'Quorum', 'Tylium', 'Algae', 'Ambrosia', 'Triad',
                               'Pyramid', 'Brig', 'Traitor', 'Scientist', 'Marine', 'XO', 'Nugget', 'Knuckledragger',
                               'Jump', 'Drive', 'Dradis', 'Contact', 'Wingman', 'Kobol', 'Lords', 'Oracle',
                               'Prophecy', 'Arrow', 'Temple', 'Settlement', 'Insurgent', 'Collaborator', 'Tribunal', 'Pegasus',
                               'Galactica', 'Liner', 'Shuttle', 'Barge', 'Tanker', 'Water', 'Ration', 'Freighter',
                               'Hangar', 'Landing', 'Run', 'Furball', 'Nuke', 'Network', 'Copy', 'Hub'])
                       [1 + floor(random() * 64)::int], 60)
FROM app_user u
WHERE u.id = g.host_user_id
  AND g.mode = 'SANDBOX';
