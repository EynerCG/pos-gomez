-- The first owner got the generic name "Dueño" when POS_OWNER_NAME was not set: show their username instead.
UPDATE users
SET name = username
WHERE role = 'OWNER' AND name IN ('Dueño', 'DueÃ±o');
