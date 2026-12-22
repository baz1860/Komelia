ALTER TABLE ImageReaderSettings
    ADD COLUMN keep_screen_on BOOLEAN DEFAULT 1 NOT NULL;
ALTER TABLE ImageReaderSettings
    ADD COLUMN orientation TEXT DEFAULT 'SYSTEM' NOT NULL;
ALTER TABLE ImageReaderSettings
    ADD COLUMN custom_brightness_enabled BOOLEAN DEFAULT 0 NOT NULL;
ALTER TABLE ImageReaderSettings
    ADD COLUMN brightness REAL DEFAULT 0.5 NOT NULL;
ALTER TABLE ImageReaderSettings
    ADD COLUMN page_turn_haptics BOOLEAN DEFAULT 0 NOT NULL;
