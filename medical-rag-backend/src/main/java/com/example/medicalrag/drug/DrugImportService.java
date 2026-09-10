package com.example.medicalrag.drug;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import tools.jackson.databind.ObjectMapper;

import java.time.OffsetDateTime;
import java.util.LinkedHashMap;

@Service
@RequiredArgsConstructor
public class DrugImportService {
    private final MfdsDrugClient client;
    private final DrugRepository repository;
    private final ObjectMapper mapper;
    private final PlatformTransactionManager transactionManager;

    // 한 요청에 한 페이지를 적재합니다. 외부 API 호출 중에는 DB 트랜잭션을 열지 않습니다.
    public DrugImportResponse importPage(DrugSearchRequest request) {
        var page = client.search(request);
        var drugs = new LinkedHashMap<String, Drug>();
        var fetchedAt = OffsetDateTime.now();
        for (var info : page.items()) {
            drugs.put(info.itemSeq(), new Drug(info, mapper.writeValueAsString(info), fetchedAt));
        }
        if (!drugs.isEmpty()) {
            new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
                for (var drug : drugs.values()) repository.upsert(drug);
            });
        }
        return new DrugImportResponse(page.pageNo(), page.numOfRows(), page.totalCount(),
                page.items().size(), drugs.size(), (long) page.pageNo() * page.numOfRows() < page.totalCount());
    }
}
