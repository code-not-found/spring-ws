package com.codenotfound.ws.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.ws.test.client.RequestMatchers.soapEnvelope;
import static org.springframework.ws.test.client.RequestMatchers.soapHeader;
import static org.springframework.ws.test.client.ResponseCreators.withPayload;

import java.math.BigInteger;

import javax.xml.namespace.QName;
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
    Source requestEnvelope = new StringSource(
        "<SOAP-ENV:Envelope xmlns:SOAP-ENV=\"http://schemas.xmlsoap.org/soap/envelope/\">"
            + "<SOAP-ENV:Header>"
            + "<ns2:listFlightsSoapHeaders xmlns:ns2=\"http://example.org/TicketAgent.xsd\">"
            + "<clientId>abc123</clientId>"
            + "</ns2:listFlightsSoapHeaders>"
            + "</SOAP-ENV:Header>"
            + "<SOAP-ENV:Body>"
            + "<ns2:listFlightsRequest xmlns:ns2=\"http://example.org/TicketAgent.xsd\"/>"
            + "</SOAP-ENV:Body>"
            + "</SOAP-ENV:Envelope>");
    Source responsePayload = new StringSource(
        "<ns2:listFlightsResponse xmlns:ns2=\"http://example.org/TicketAgent.xsd\">"
            + "<flightNumber>101</flightNumber>"
            + "</ns2:listFlightsResponse>");

    // check that the header is present, and that the complete envelope is as expected
    mockWebServiceServer
        .expect(soapHeader(new QName("http://example.org/TicketAgent.xsd", "listFlightsSoapHeaders")))
        .andExpect(soapEnvelope(requestEnvelope)).andRespond(withPayload(responsePayload));

    assertThat(ticketAgentClient.listFlights()).containsExactly(BigInteger.valueOf(101));

    mockWebServiceServer.verify();
  }
}
