-- The default owner name was read from application.properties as ISO-8859-1, so "Dueño" was stored as "DueÃ±o".
-- Re-decode names that carry that pattern (UTF-8 bytes read as Latin-1) back to UTF-8.
UPDATE users
SET name = convert_from(convert_to(name, 'LATIN1'), 'UTF8')
WHERE name LIKE '%Ã%';
