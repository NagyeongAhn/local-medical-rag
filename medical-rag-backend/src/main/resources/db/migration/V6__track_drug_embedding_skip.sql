ALTER TABLE drug
    ADD COLUMN embedding_skipped_version BIGINT;

COMMENT ON COLUMN drug.embedding_skipped_version IS
    '임베딩할 항목이 없어 건너뛴 content_version. 원문 변경 시 버전이 달라져 다시 검사된다.';
