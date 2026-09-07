CREATE TABLE medical_document
(
    id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    original_filename VARCHAR(255)             NOT NULL,
    content_type      VARCHAR(100)             NOT NULL,
    file_size         BIGINT                   NOT NULL,
    page_count        INTEGER                  NOT NULL,
    created_at        TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT chk_medical_document_file_size
        CHECK (file_size > 0),

    CONSTRAINT chk_medical_document_page_count
        CHECK (page_count > 0)
);

CREATE TABLE medical_document_page
(
    id          BIGSERIAL PRIMARY KEY,
    document_id UUID    NOT NULL,
    page_number INTEGER NOT NULL,
    content     TEXT    NOT NULL,

    CONSTRAINT fk_medical_document_page_document
        FOREIGN KEY (document_id)
            REFERENCES medical_document (id)
            ON DELETE CASCADE,

    CONSTRAINT uq_medical_document_page
        UNIQUE (document_id, page_number),

    CONSTRAINT chk_medical_document_page_number
        CHECK (page_number > 0)
);

CREATE INDEX idx_medical_document_page_document_id
    ON medical_document_page (document_id);