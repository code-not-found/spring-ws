package com.codenotfound.ws.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.ws.test.client.RequestMatchers.payload;
import static org.springframework.ws.test.client.ResponseCreators.withPayload;

import java.math.BigInteger;

import javax.xml.transform.Source;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webservices.test.autoconfigure.client.WebServiceClientTest;
import org.springframework.context.annotation.Import;
import org.springframework.ws.test.client.MockWebServiceServer;
import org.springframework.xml.transform.StringSource;

@WebServiceClientTest(TicketAgentClient.class)
@Import(ClientConfig.class)
class TicketAgentClientTest {

  @Autowired
  private TicketAgentClient ticketAgentClient;

  @Autowired
  private MockWebServiceServer mockWebServiceServer;

  @Test
  void testListFlights() {
    Source requestPayload = new StringSource(
        "<ns2:listFlightsRequest xmlns:ns2=\"http://example.org/TicketAgent.xsd\"/>");
    Source responsePayload = new StringSource(
        "<ns2:listFlightsResponse xmlns:ns2=\"http://example.org/TicketAgent.xsd\">"
            + "<flightNumber>101</flightNumber>"
            + "</ns2:listFlightsResponse>");

    // check that the request contains the SOAPAction, using our own matcher
    mockWebServiceServer
        .expect(new SoapActionMatcher(TicketAgentClient.LIST_FLIGHTS_SOAP_ACTION))
        .andExpect(payload(requestPayload)).andRespond(withPayload(responsePayload));

    assertThat(ticketAgentClient.listFlights()).containsExactly(BigInteger.valueOf(101));

    mockWebServiceServer.verify();
  }
}
