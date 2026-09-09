CREATE TABLE medical_document_chunk
(
    id          BIGSERIAL PRIMARY KEY,
    document_id UUID    NOT NULL,
    page_number INTEGER NOT NULL,
    chunk_index INTEGER NOT NULL,
    content     TEXT    NOT NULL,

    CONSTRAINT fk_medical_document_chunk_document
        FOREIGN KEY (document_id)
            REFERENCES medical_document (id)
            ON DELETE CASCADE,

    CONSTRAINT uq_medical_document_chunk
        UNIQUE (document_id, chunk_index),

    CONSTRAINT chk_medical_document_chunk_page_number
        CHECK (page_number > 0),

    CONSTRAINT chk_medical_document_chunk_index
        CHECK (chunk_index >= 0)
);
