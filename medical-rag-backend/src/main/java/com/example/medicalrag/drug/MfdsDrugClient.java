package com.example.medicalrag.drug;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriUtils;
import java.nio.charset.StandardCharsets;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.regex.Pattern;

@Service
public class MfdsDrugClient {
    private static final Pattern XML_CODE = Pattern.compile(
            "<(?:returnReasonCode|resultCode)>\\s*([0-9]{1,3})\\s*</(?:returnReasonCode|resultCode)>");
    private final RestClient client;
    private final ObjectMapper mapper;
    private final String serviceKey;

    public MfdsDrugClient(@Qualifier("mfdsRestClient") RestClient client, ObjectMapper mapper,
                          @Value("${mfds.service-key:}") String serviceKey) {
        this.client = client;
        this.mapper = mapper;
        this.serviceKey = serviceKey;
    }

    public DrugSearchResponse search(DrugSearchRequest request) {
        if (!StringUtils.hasText(serviceKey)) {
            throw new MfdsApiException(HttpStatus.SERVICE_UNAVAILABLE, "MFDS_NOT_CONFIGURED",
                    ".env의 MFDS_SERVICE_KEY를 설정하고 백엔드를 재시작해 주세요.");
        }
        // Encoding 키도 수용하되 원래 '+'를 공백으로 바꾸지 않고 퍼센트 인코딩만 해제합니다.
        var variables = new LinkedHashMap<String, Object>();
        try {
            variables.put("serviceKey", UriUtils.decode(serviceKey.strip(), StandardCharsets.UTF_8));
        } catch (IllegalArgumentException exception) {
            throw providerError("30");
        }
        variables.put("pageNo", request.page());
        variables.put("numOfRows", request.size());
        variables.put("type", "json");
        if (StringUtils.hasText(request.itemName())) variables.put("itemName", request.itemName().strip());
        if (StringUtils.hasText(request.itemSeq())) variables.put("itemSeq", request.itemSeq());

        try {
            String raw = client.get().uri(builder -> {
                builder.path("/getDrbEasyDrugList");
                variables.keySet().forEach(name -> builder.queryParam(name, "{" + name + "}"));
                return builder.build(variables);
            }).accept(MediaType.APPLICATION_JSON).retrieve()
                    .onStatus(status -> status.isError(), (req, res) -> {
                        if (res.getStatusCode().value() == 401 || res.getStatusCode().value() == 403) throw providerError("30");
                        if (res.getStatusCode().value() == 429) throw providerError("22");
                        throw unavailable();
                    }).body(String.class);
            if (!StringUtils.hasText(raw)) throw invalidResponse();
            // 공공데이터 게이트웨이는 type=json 요청에도 XML 오류를 반환할 수 있습니다.
            if (raw.stripLeading().startsWith("<")) {
                var match = XML_CODE.matcher(raw);
                if (match.find()) throw providerError(match.group(1));
                throw invalidResponse();
            }
            var root = mapper.readTree(raw);
            if (root.has("response")) root = root.get("response");
            String code = root.path("header").path("resultCode").asString("");
            if (!"00".equals(code)) throw providerError(code);
            var body = root.path("body");
            if (!body.isObject() || !body.hasNonNull("totalCount")) throw invalidResponse();
            long total = Long.parseLong(body.get("totalCount").asString());
            if (total < 0) throw invalidResponse();
            var items = body.path("items");
            var drugs = new ArrayList<DrugInfo>();
            if (items.isArray()) {
                for (var item : items) {
                    DrugInfo drug = mapper.treeToValue(item, DrugInfo.class);
                    if (drug == null || !StringUtils.hasText(drug.itemSeq()) || !StringUtils.hasText(drug.itemName())) {
                        throw invalidResponse();
                    }
                    drugs.add(drug);
                }
            } else if (!items.isMissingNode() && !items.isNull() && !(items.isString() && items.asString().isBlank())) {
                throw invalidResponse();
            }
            if (total == 0 && !drugs.isEmpty()) throw invalidResponse();
            return new DrugSearchResponse(request.page(), request.size(), total, java.util.List.copyOf(drugs));
        } catch (MfdsApiException exception) {
            throw exception;
        } catch (org.springframework.web.client.RestClientException exception) {
            throw unavailable();
        } catch (RuntimeException exception) {
            throw invalidResponse();
        }
    }

    private static MfdsApiException providerError(String code) {
        return switch (code) {
            case "20", "30", "31", "32" -> new MfdsApiException(HttpStatus.SERVICE_UNAVAILABLE,
                    "MFDS_AUTH_ERROR", "식약처 인증에 실패했습니다. Decoding 인증키와 e약은요 활용승인 상태를 확인해 주세요.");
            case "22", "23" -> new MfdsApiException(HttpStatus.SERVICE_UNAVAILABLE,
                    "MFDS_RATE_LIMIT", "식약처 API 호출 한도를 초과했습니다. 잠시 후 다시 시도해 주세요.");
            default -> new MfdsApiException(HttpStatus.BAD_GATEWAY,
                    "MFDS_API_ERROR", "식약처 API가 오류를 반환했습니다. 서비스 상태와 활용승인 상태를 확인해 주세요.");
        };
    }

    private static MfdsApiException unavailable() {
        return new MfdsApiException(HttpStatus.BAD_GATEWAY, "MFDS_UNAVAILABLE",
                "식약처 API에 연결할 수 없습니다. 잠시 후 다시 시도해 주세요.");
    }

    private static MfdsApiException invalidResponse() {
        return new MfdsApiException(HttpStatus.BAD_GATEWAY, "MFDS_INVALID_RESPONSE",
                "식약처 API 응답 형식이 올바르지 않습니다.");
    }
}
