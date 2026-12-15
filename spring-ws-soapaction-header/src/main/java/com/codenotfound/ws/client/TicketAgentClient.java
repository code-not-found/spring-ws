package com.codenotfound.ws.client;

import java.math.BigInteger;
import java.util.List;

import org.example.ticketagent.ObjectFactory;
import org.example.ticketagent.TFlightsResponse;
import org.example.ticketagent.TListFlights;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.ws.client.core.WebServiceTemplate;
import org.springframework.ws.soap.client.core.SoapActionCallback;

import jakarta.xml.bind.JAXBElement;

@Component
public class TicketAgentClient {

  public static final String LIST_FLIGHTS_SOAP_ACTION =
      "http://example.com/TicketAgent/listFlights";

  private static final Logger LOGGER = LoggerFactory.getLogger(TicketAgentClient.class);

  private final WebServiceTemplate webServiceTemplate;

  public TicketAgentClient(WebServiceTemplate webServiceTemplate) {
    this.webServiceTemplate = webServiceTemplate;
  }

  @SuppressWarnings("unchecked")
  public List<BigInteger> listFlights() {
    ObjectFactory factory = new ObjectFactory();
    JAXBElement<TListFlights> request =
        factory.createListFlightsRequest(factory.createTListFlights());

    LOGGER.info("Client sending listFlightsRequest with SOAPAction={}", LIST_FLIGHTS_SOAP_ACTION);

    // the SoapActionCallback sets the SOAPAction before the request is sent
    JAXBElement<TFlightsResponse> response =
        (JAXBElement<TFlightsResponse>) webServiceTemplate.marshalSendAndReceive(request,
            new SoapActionCallback(LIST_FLIGHTS_SOAP_ACTION));

    LOGGER.info("Client received flights={}", response.getValue().getFlightNumber());
    return response.getValue().getFlightNumber();
  }
}
