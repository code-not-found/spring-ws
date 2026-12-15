package com.codenotfound.ws.endpoint;

import java.math.BigInteger;

import org.example.ticketagent.ListFlightsSoapHeaders;
import org.example.ticketagent.ObjectFactory;
import org.example.ticketagent.TFlightsResponse;
import org.example.ticketagent.TListFlights;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ws.server.endpoint.annotation.Endpoint;
import org.springframework.ws.server.endpoint.annotation.PayloadRoot;
import org.springframework.ws.server.endpoint.annotation.RequestPayload;
import org.springframework.ws.server.endpoint.annotation.ResponsePayload;
import org.springframework.ws.soap.SoapHeaderElement;
import org.springframework.ws.soap.server.endpoint.annotation.SoapHeader;

import jakarta.xml.bind.JAXB;
import jakarta.xml.bind.JAXBElement;

@Endpoint
public class TicketAgentEndpoint {

  private static final String NAMESPACE_URI = "http://example.org/TicketAgent.xsd";

  private static final String GOLD_CLIENT_ID = "abc123";

  private static final Logger LOGGER = LoggerFactory.getLogger(TicketAgentEndpoint.class);

  @PayloadRoot(namespace = NAMESPACE_URI, localPart = "listFlightsRequest")
  @ResponsePayload
  public JAXBElement<TFlightsResponse> listFlights(
      @RequestPayload JAXBElement<TListFlights> request,
      @SoapHeader("{" + NAMESPACE_URI + "}listFlightsSoapHeaders") SoapHeaderElement header) {
    ObjectFactory factory = new ObjectFactory();
    TFlightsResponse tFlightsResponse = factory.createTFlightsResponse();
    tFlightsResponse.getFlightNumber().add(BigInteger.valueOf(101));

    // the header element is null when the SOAP header of the request does not contain it
    if (header != null) {
      String clientId =
          JAXB.unmarshal(header.getSource(), ListFlightsSoapHeaders.class).getClientId();
      LOGGER.info("Endpoint received clientId={}", clientId);

      // our gold client gets an extra flight
      if (GOLD_CLIENT_ID.equals(clientId)) {
        tFlightsResponse.getFlightNumber().add(BigInteger.valueOf(202));
      }
    } else {
      LOGGER.info("Endpoint received no listFlightsSoapHeaders");
    }

    return factory.createListFlightsResponse(tFlightsResponse);
  }
}
