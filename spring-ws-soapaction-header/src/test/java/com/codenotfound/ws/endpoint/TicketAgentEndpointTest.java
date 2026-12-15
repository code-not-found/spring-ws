package com.codenotfound.ws.endpoint;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.ws.test.server.RequestCreators.withPayload;
import static org.springframework.ws.test.server.ResponseMatchers.payload;

import javax.xml.transform.Source;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webservices.test.autoconfigure.server.WebServiceServerTest;
import org.springframework.ws.test.server.MockWebServiceClient;
import org.springframework.xml.transform.StringSource;

// the mock client logs a stack trace when no endpoint is found: the second test expects that
@WebServiceServerTest(value = TicketAgentEndpoint.class,
    properties = "logging.level.org.springframework.ws.test.server.MockWebServiceClient=OFF")
class TicketAgentEndpointTest {

  private static final Source REQUEST_PAYLOAD = new StringSource(
      "<ns2:listFlightsRequest xmlns:ns2=\"http://example.org/TicketAgent.xsd\"/>");

  @Autowired
  private MockWebServiceClient mockWebServiceClient;

  @Test
  void testListFlights() {
    Source responsePayload = new StringSource(
        "<ns2:listFlightsResponse xmlns:ns2=\"http://example.org/TicketAgent.xsd\">"
            + "<flightNumber>101</flightNumber>"
            + "</ns2:listFlightsResponse>");

    mockWebServiceClient
        .sendRequest(
            new SoapActionCreator(REQUEST_PAYLOAD, TicketAgentEndpoint.LIST_FLIGHTS_SOAP_ACTION))
        .andExpect(payload(responsePayload));
  }

  @Test
  void testListFlightsWithoutSoapAction() {
    // without the SOAPAction, the same payload does not match any endpoint method
    assertThatThrownBy(() -> mockWebServiceClient.sendRequest(withPayload(REQUEST_PAYLOAD)))
        .isInstanceOf(AssertionError.class)
        .hasMessageStartingWith("No endpoint can be found for request");
  }
}
