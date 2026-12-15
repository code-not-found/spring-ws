package com.codenotfound.ws.client;

import java.math.BigInteger;
import java.util.List;

import org.example.ticketagent.ObjectFactory;
import org.example.ticketagent.TFlightsResponse;
import org.example.ticketagent.TListFlights;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.ws.client.WebServiceIOException;
import org.springframework.ws.client.core.WebServiceTemplate;

import jakarta.xml.bind.JAXBElement;

@Component
public class TicketAgentClient {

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

    try {
      JAXBElement<TFlightsResponse> response =
          (JAXBElement<TFlightsResponse>) webServiceTemplate.marshalSendAndReceive(request);
      LOGGER.info("Client received flights={}", response.getValue().getFlightNumber());
      return response.getValue().getFlightNumber();
    } catch (WebServiceIOException e) {
      // a timeout is an I/O error: return no flights instead of failing
      LOGGER.error("Client unable to list the flights: {}", e.getMostSpecificCause().toString());
      return List.of();
    }
  }
}
