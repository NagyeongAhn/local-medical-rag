# 의약품 임베딩 배치

저장된 의약품 중 현재 데이터 버전과 임베딩 모델로 처리되지 않은 품목을 일정 개수씩 임베딩합니다.
이미 완료된 품목은 다시 처리하지 않습니다. 원문이 바뀌면 content_version이 증가하므로 다시 처리 대상이 됩니다.

## Postman

`POST http://localhost:8080/api/drugs/embeddings/batch`

Body → raw → JSON:

```json
{
  "batchSize": 10
}
```

Body를 보내지 않으면 10건을 처리합니다. batchSize는 1~100입니다.
처음에는 10으로 실행 시간과 Ollama 상태를 확인한 뒤 필요하면 50 또는 100으로 높입니다.

응답 예시:

```json
{
  "model": "bge-m3",
  "dimensions": 1024,
  "selectedCount": 10,
  "embeddedCount": 10,
  "skippedCount": 0,
  "chunkCount": 43,
  "remainingCount": 4752,
  "hasNext": true,
  "embeddedItemSeqs": ["..."],
  "skippedItemSeqs": []
}
```

- selectedCount: 이번 요청에서 선택한 품목 수
- embeddedCount: 임베딩 저장을 완료한 품목 수
- skippedCount: 임베딩할 항목 내용이 없어 건너뛴 품목 수
- chunkCount: 이번 요청에서 저장한 총 청크 수
- remainingCount: 아직 처리해야 하는 품목 수
- hasNext: 다음 배치 실행 필요 여부

`hasNext`가 true이면 같은 요청을 다시 보냅니다. false이면 현재 모델과 데이터 버전 기준 배치가 끝난 것입니다.
Ollama 호출이 중간에 실패하면 503을 반환합니다. 그 전에 완료된 품목은 저장되어 있으므로
Ollama 상태를 확인한 뒤 같은 요청을 다시 보내면 남은 품목부터 이어집니다.

동시에 여러 배치 요청을 실행하지 마세요. 한 요청이 끝난 뒤 다음 요청을 보내야 중복 계산을 피할 수 있습니다.
전체 처리 시간은 품목 수, 항목 수, 장비 성능에 따라 길어질 수 있습니다.
