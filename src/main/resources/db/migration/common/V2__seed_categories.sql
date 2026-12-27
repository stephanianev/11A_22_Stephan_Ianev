-- V2: the three categories every new vault starts with (docs/database.md, section 6).
-- General has the fixed id 1, because the app uses it as the default category
-- and never lets it be deleted (D2).
INSERT INTO category (id, name, max_password_age_days) VALUES
    (1, 'General', 365),
    (2, 'Work', 180),
    (3, 'Finance', 90);

-- H2 does not move the identity past ids that were inserted explicitly.
-- Without this restart, the first custom category would get id 1 and fail
-- with a duplicate-key error.
ALTER TABLE category ALTER COLUMN id RESTART WITH 4;
