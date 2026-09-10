ALTER TABLE drug ADD COLUMN content_version BIGINT NOT NULL DEFAULT 1;

CREATE TABLE drug_chunk (
    id BIGSERIAL PRIMARY KEY,
    item_seq VARCHAR(20) NOT NULL REFERENCES drug(item_seq) ON DELETE CASCADE,
    section VARCHAR(30) NOT NULL CHECK (section IN ('EFFICACY', 'USE_METHOD', 'WARNING', 'PRECAUTIONS', 'INTERACTIONS', 'SIDE_EFFECTS', 'STORAGE')),
    chunk_index INTEGER NOT NULL CHECK (chunk_index >= 0),
    content TEXT NOT NULL,
    embedding_input TEXT NOT NULL,
    embedding vector(1024) NOT NULL,
    embedding_model TEXT NOT NULL,
    content_version BIGINT NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (item_seq, section, chunk_index)
);

-- 원문이 갱신되면 이전 벡터를 즉시 제거합니다. 재수집 시각만 바뀌면 유지합니다.
CREATE FUNCTION invalidate_drug_chunks() RETURNS TRIGGER LANGUAGE plpgsql AS $$
BEGIN
    IF ROW(NEW.item_name, NEW.entp_name, NEW.efficacy, NEW.use_method, NEW.warning, NEW.precautions, NEW.interactions, NEW.side_effects, NEW.storage_method, NEW.source_open_date, NEW.source_update_date, NEW.source_url, NEW.source_payload)
       IS DISTINCT FROM ROW(OLD.item_name, OLD.entp_name, OLD.efficacy, OLD.use_method, OLD.warning, OLD.precautions, OLD.interactions, OLD.side_effects, OLD.storage_method, OLD.source_open_date, OLD.source_update_date, OLD.source_url, OLD.source_payload) THEN
        NEW.content_version := OLD.content_version + 1;
        DELETE FROM drug_chunk WHERE item_seq = OLD.item_seq;
    ELSE
        NEW.content_version := OLD.content_version;
    END IF;
    RETURN NEW;
END;
$$;

CREATE TRIGGER drug_content_changed BEFORE UPDATE ON drug
FOR EACH ROW EXECUTE FUNCTION invalidate_drug_chunks();
