-- Either a hex color (#1A73E8) or an image URL. Null: no avatar chosen yet.
ALTER TABLE users ADD COLUMN avatar VARCHAR(500);
