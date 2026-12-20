CREATE TABLE READLIST
(
    id                 TEXT    NOT NULL PRIMARY KEY,
    server_id          TEXT    NOT NULL,
    name               TEXT    NOT NULL,
    summary            TEXT    NOT NULL,
    ordered            BOOLEAN NOT NULL,
    created_date       INTEGER NOT NULL,
    last_modified_date INTEGER NOT NULL,
    FOREIGN KEY (server_id) REFERENCES OFFLINE_MEDIA_SERVER (id)
);
CREATE INDEX IF NOT EXISTS readlist__server_id_idx ON READLIST (server_id);

-- book_id has no foreign key: the list keeps books that haven't been downloaded
-- so their position survives partial downloads
CREATE TABLE READLIST_BOOK
(
    readlist_id TEXT    NOT NULL,
    book_id     TEXT    NOT NULL,
    number      INTEGER NOT NULL,
    PRIMARY KEY (readlist_id, book_id),
    FOREIGN KEY (readlist_id) REFERENCES READLIST (id)
);
CREATE INDEX IF NOT EXISTS readlist_book__book_id_idx ON READLIST_BOOK (book_id);
