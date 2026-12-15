package com.codenotfound.ws.endpoint;

import static org.springframework.ws.test.server.RequestCreators.withSoapEnvelope;
import static org.springframework.ws.test.server.ResponseMatchers.payload;
import static org.springframework.ws.test.server.ResponseMatchers.serverOrReceiverFault;

import javax.xml.transform.Source;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webservices.test.autoconfigure.server.WebServiceServerTest;
import org.springframework.ws.test.server.MockWebServiceClient;
import org.springframework.xml.transform.StringSource;

@WebServiceServerTest(TicketAgentEndpoint.class)
class TicketAgentEndpointTest {

  @Autowired
  private MockWebServiceClient mockWebServiceClient;

  @Test
  void testListFlightsWithGoldClientId() {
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
            + "<flightNumber>202</flightNumber>"
            + "</ns2:listFlightsResponse>");

    mockWebServiceClient.sendRequest(withSoapEnvelope(requestEnvelope))
        .andExpect(payload(responsePayload));
  }

  @Test
  void testListFlightsWithoutHeaderElement() {
    // a SOAP header, but without the listFlightsSoapHeaders element
    Source requestEnvelope = new StringSource(
        "<SOAP-ENV:Envelope xmlns:SOAP-ENV=\"http://schemas.xmlsoap.org/soap/envelope/\">"
            + "<SOAP-ENV:Header/>"
            + "<SOAP-ENV:Body>"
            + "<ns2:listFlightsRequest xmlns:ns2=\"http://example.org/TicketAgent.xsd\"/>"
            + "</SOAP-ENV:Body>"
            + "</SOAP-ENV:Envelope>");
    Source responsePayload = new StringSource(
        "<ns2:listFlightsResponse xmlns:ns2=\"http://example.org/TicketAgent.xsd\">"
            + "<flightNumber>101</flightNumber>"
            + "</ns2:listFlightsResponse>");

    mockWebServiceClient.sendRequest(withSoapEnvelope(requestEnvelope))
        .andExpect(payload(responsePayload));
  }

  @Test
  void testListFlightsWithoutSoapHeader() {
    // no SOAP header at all: Spring WS cannot resolve the @SoapHeader parameter
    Source requestEnvelope = new StringSource(
        "<SOAP-ENV:Envelope xmlns:SOAP-ENV=\"http://schemas.xmlsoap.org/soap/envelope/\">"
            + "<SOAP-ENV:Body>"
            + "<ns2:listFlightsRequest xmlns:ns2=\"http://example.org/TicketAgent.xsd\"/>"
            + "</SOAP-ENV:Body>"
            + "</SOAP-ENV:Envelope>");

    mockWebServiceClient.sendRequest(withSoapEnvelope(requestEnvelope))
        .andExpect(serverOrReceiverFault("SOAP header is null"));
  }
}
