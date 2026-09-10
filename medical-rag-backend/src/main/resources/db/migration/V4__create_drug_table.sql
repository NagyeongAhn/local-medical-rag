CREATE TABLE drug
(
    item_seq VARCHAR(20) PRIMARY KEY,
    item_name TEXT NOT NULL,
    entp_name TEXT,
    efficacy TEXT,
    use_method TEXT,
    warning TEXT,
    precautions TEXT,
    interactions TEXT,
    side_effects TEXT,
    storage_method TEXT,
    source_open_date TEXT,
    source_update_date TEXT,
    image_url TEXT,
    source_url TEXT NOT NULL,
    source_payload TEXT NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    fetched_at TIMESTAMP WITH TIME ZONE NOT NULL
);
