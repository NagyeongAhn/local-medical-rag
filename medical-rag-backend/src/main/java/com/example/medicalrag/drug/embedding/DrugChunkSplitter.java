package com.example.medicalrag.drug.embedding;

import com.example.medicalrag.document.service.TextChunkService;
import lombok.RequiredArgsConstructor;
import org.jsoup.Jsoup;
import org.springframework.stereotype.Service;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class DrugChunkSplitter {
    private final TextChunkService splitter;
    public record Chunk(DrugSection section, int index, String content, String embeddingInput) {}

    public List<Chunk> split(DrugVectorRepository.Snapshot drug) {
        var chunks = new ArrayList<Chunk>();
        for (var section : DrugSection.values()) {
            String raw = drug.sections().get(section);
            if (raw == null || raw.isBlank()) continue;
            // HTML을 파싱할 뿐 외부 주소에 접속하지 않습니다. 원본은 drug 테이블에 유지합니다.
            var html = Jsoup.parseBodyFragment(raw);
            html.select("script,style").remove();
            String text = html.body().text();
            int index = 0;
            for (String content : splitter.split(text)) {
                String input = "제품명: " + drug.itemName() + "\n업체명: "
                        + (drug.entpName() == null ? "" : drug.entpName())
                        + "\n항목: " + section.label + "\n내용: " + content;
                chunks.add(new Chunk(section, index++, content, input));
            }
        }
        return chunks;
    }
}
