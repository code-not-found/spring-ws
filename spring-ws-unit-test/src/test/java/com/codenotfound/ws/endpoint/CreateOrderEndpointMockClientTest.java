package com.codenotfound.ws.endpoint;

import static org.springframework.ws.test.server.RequestCreators.withPayload;
import static org.springframework.ws.test.server.ResponseMatchers.noFault;
import static org.springframework.ws.test.server.ResponseMatchers.xpath;

import java.util.Map;

import javax.xml.transform.Source;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webservices.test.autoconfigure.server.WebServiceServerTest;
import org.springframework.ws.test.server.MockWebServiceClient;
import org.springframework.xml.transform.StringSource;

@WebServiceServerTest(CreateOrderEndpoint.class)
class CreateOrderEndpointMockClientTest {

  private static final Map<String, String> NAMESPACES =
      Map.of("ns2", "http://codenotfound.com/types/order");

  @Autowired
  private MockWebServiceClient mockWebServiceClient;

  @Test
  void testCreateOrder() {
    Source requestPayload = new StringSource(
        "<ns2:order xmlns:ns2=\"http://codenotfound.com/types/order\">"
            + "<ns2:customer>"
            + "<ns2:firstName>John</ns2:firstName>"
            + "<ns2:lastName>Doe</ns2:lastName>"
            + "</ns2:customer>"
            + "<ns2:lineItems>"
            + "<ns2:lineItem>"
            + "<ns2:product>"
            + "<ns2:id>1</ns2:id>"
            + "<ns2:name>batman action figure</ns2:name>"
            + "</ns2:product>"
            + "<ns2:quantity>1</ns2:quantity>"
            + "</ns2:lineItem>"
            + "</ns2:lineItems>"
            + "</ns2:order>");

    // the confirmation id is random, so we only check that it is there
    mockWebServiceClient.sendRequest(withPayload(requestPayload)).andExpect(noFault())
        .andExpect(xpath("/ns2:orderConfirmation/ns2:confirmationId", NAMESPACES).exists());
  }
}
