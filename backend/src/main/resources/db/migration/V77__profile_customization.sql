-- What each person chose for his page, in the shape of the backend's ProfileCustomization: nothing until he does.
ALTER TABLE app_user
    ADD COLUMN profile_customization jsonb NOT NULL DEFAULT '{}';
