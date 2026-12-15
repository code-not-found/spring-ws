package com.codenotfound.ws.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.ws.test.client.RequestMatchers.connectionTo;
import static org.springframework.ws.test.client.RequestMatchers.payload;
import static org.springframework.ws.test.client.ResponseCreators.withPayload;

import javax.xml.transform.Source;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webservices.test.autoconfigure.client.WebServiceClientTest;
import org.springframework.context.annotation.Import;
import org.springframework.ws.test.client.MockWebServiceServer;
import org.springframework.xml.transform.StringSource;

import com.codenotfound.ws.Orders;

@WebServiceClientTest(CreateOrderClient.class)
@Import(ClientConfig.class)
class CreateOrderClientMockServerTest {

  @Autowired
  private CreateOrderClient createOrderClient;

  @Autowired
  private MockWebServiceServer mockWebServiceServer;

  @Test
  void testCreateOrder() {
    Source requestPayload = new StringSource(
        "<ns2:order xmlns:ns2=\"http://codenotfound.com/types/order\">"
            + "<ns2:customer>"
            + "<ns2:firstName>Jane</ns2:firstName>"
            + "<ns2:lastName>Doe</ns2:lastName>"
            + "</ns2:customer>"
            + "<ns2:lineItems>"
            + "<ns2:lineItem>"
            + "<ns2:product>"
            + "<ns2:id>2</ns2:id>"
            + "<ns2:name>superman action figure</ns2:name>"
            + "</ns2:product>"
            + "<ns2:quantity>1</ns2:quantity>"
            + "</ns2:lineItem>"
            + "</ns2:lineItems>"
            + "</ns2:order>");
    Source responsePayload = new StringSource(
        "<ns2:orderConfirmation xmlns:ns2=\"http://codenotfound.com/types/order\">"
            + "<ns2:confirmationId>5678</ns2:confirmationId>"
            + "</ns2:orderConfirmation>");

    mockWebServiceServer.expect(connectionTo("http://localhost:8080/codenotfound/ws/order"))
        .andExpect(payload(requestPayload)).andRespond(withPayload(responsePayload));

    assertThat(createOrderClient.createOrder(Orders.customer(), Orders.lineItems()))
        .isEqualTo("5678");

    mockWebServiceServer.verify();
  }
}
