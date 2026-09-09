CREATE EXTENSION IF NOT EXISTS vector;

ALTER TABLE medical_document_chunk
    ADD COLUMN embedding vector(1024),
    ADD COLUMN embedding_model VARCHAR(255),
    ADD COLUMN embedded_at TIMESTAMP WITH TIME ZONE,
    ADD CONSTRAINT chk_medical_document_chunk_embedding_metadata
        CHECK ((embedding IS NULL AND embedding_model IS NULL AND embedded_at IS NULL)
            OR (embedding IS NOT NULL AND embedding_model IS NOT NULL AND embedded_at IS NOT NULL));

-- 초기에는 문서 내 모든 벡터를 비교합니다. 근사 검색 인덱스는 성능 평가 후 추가합니다.
