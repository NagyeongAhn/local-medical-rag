package com.example.medicalrag.drug;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.ObjectMapper;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class MfdsDrugClientTest {
    private final RestClient.Builder builder = RestClient.builder().baseUrl("https://example.test");
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    private final MfdsDrugClient client = new MfdsDrugClient(builder.build(), new ObjectMapper(), "test+/=key");
    private final DrugSearchRequest request = new DrugSearchRequest("타이레놀", null, null, null);

    @Test
    void encodesKeyOnceAndMapsItemsIncludingUnknownFields() {
        server.expect(req -> {
            String query = req.getURI().getRawQuery();
            assertTrue(query.contains("serviceKey=test%2B%2F%3Dkey"));
            assertTrue(query.contains("itemName=%ED%83%80%EC%9D%B4%EB%A0%88%EB%86%80"));
            assertTrue(query.contains("pageNo=1"));
        }).andRespond(withSuccess("""
                {"header":{"resultCode":"00"},"body":{"totalCount":1,"items":[
                {"itemSeq":"123","itemName":"테스트제품","efcyQesitm":"원문","unknown":"extra"}]}}
                """, MediaType.APPLICATION_JSON));
        var result = client.search(request);
        assertEquals(1, result.totalCount());
        assertEquals("123", result.items().getFirst().itemSeq());
        assertEquals("원문", result.items().getFirst().efcyQesitm());
        assertNull(result.items().getFirst().intrcQesitm());
        server.verify();
    }

    @Test
    void encodedKeyIsNotDoubleEncoded() {
        var encoded = new MfdsDrugClient(builder.build(), new ObjectMapper(), "test%2B%2F%3Dkey");
        server.expect(req -> assertTrue(req.getURI().getRawQuery().contains("serviceKey=test%2B%2F%3Dkey")))
                .andRespond(withSuccess("{\"header\":{\"resultCode\":\"00\"},\"body\":{\"totalCount\":0}}",
                        MediaType.APPLICATION_JSON));
        assertTrue(encoded.search(request).items().isEmpty());
        server.verify();
    }

    @Test
    void zeroResultsAreAnEmptyList() {
        server.expect(anything()).andRespond(withSuccess("""
                {"header":{"resultCode":"00"},"body":{"totalCount":0,"items":null}}
                """, MediaType.APPLICATION_JSON));
        assertTrue(client.search(request).items().isEmpty());
    }

    @Test
    void missingKeyDoesNotCallUpstream() {
        var missing = new MfdsDrugClient(builder.build(), new ObjectMapper(), " ");
        assertEquals("MFDS_NOT_CONFIGURED", assertThrows(MfdsApiException.class, () -> missing.search(request)).getCode());
        server.verify();
    }

    @Test
    void jsonAuthenticationErrorDoesNotLeakProviderMessageOrKey() {
        server.expect(anything()).andRespond(withSuccess("""
                {"header":{"resultCode":"30","resultMsg":"secret-key-in-error"}}
                """, MediaType.APPLICATION_JSON));
        var error = assertThrows(MfdsApiException.class, () -> client.search(request));
        assertEquals("MFDS_AUTH_ERROR", error.getCode());
        assertFalse(error.toString().contains("secret-key"));
        assertNull(error.getCause());
    }

    @Test
    void xmlGatewayLimitErrorIsRecognized() {
        server.expect(anything()).andRespond(withSuccess("""
                <OpenAPI_ServiceResponse><cmmMsgHeader><returnReasonCode>22</returnReasonCode></cmmMsgHeader></OpenAPI_ServiceResponse>
                """, MediaType.APPLICATION_XML));
        assertEquals("MFDS_RATE_LIMIT", assertThrows(MfdsApiException.class, () -> client.search(request)).getCode());
    }

    @Test
    void malformedResponseIsNotReturnedAsSuccessfulEmptyResult() {
        server.expect(anything()).andRespond(withSuccess("{broken", MediaType.APPLICATION_JSON));
        assertEquals("MFDS_INVALID_RESPONSE", assertThrows(MfdsApiException.class, () -> client.search(request)).getCode());
    }

    @Test
    void httpFailureDoesNotLeakRequestUrl() {
        server.expect(anything()).andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR).body("secret-key-in-error"));
        var error = assertThrows(MfdsApiException.class, () -> client.search(request));
        assertEquals("MFDS_UNAVAILABLE", error.getCode());
        assertFalse(error.toString().contains("test+/=key"));
        assertNull(error.getCause());
    }
}
