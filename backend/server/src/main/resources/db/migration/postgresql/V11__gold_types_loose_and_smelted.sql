-- Gold types are now only loose (suelto) and smelted (fundido): jewelry and mine gold become loose.
UPDATE purchase_lines SET gold_type = 'LOOSE' WHERE gold_type IN ('JEWELRY', 'MINE');
