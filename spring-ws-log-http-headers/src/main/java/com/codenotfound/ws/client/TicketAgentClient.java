package com.codenotfound.ws.client;

import java.math.BigInteger;
import java.util.List;

import org.example.ticketagent.ObjectFactory;
import org.example.ticketagent.TFlightsResponse;
import org.example.ticketagent.TListFlights;
import org.springframework.stereotype.Component;
import org.springframework.ws.client.core.WebServiceTemplate;

import jakarta.xml.bind.JAXBElement;

@Component
public class TicketAgentClient {

  private final WebServiceTemplate webServiceTemplate;

  public TicketAgentClient(WebServiceTemplate webServiceTemplate) {
    this.webServiceTemplate = webServiceTemplate;
  }

  @SuppressWarnings("unchecked")
  public List<BigInteger> listFlights() {
    ObjectFactory factory = new ObjectFactory();
    JAXBElement<TListFlights> request =
        factory.createListFlightsRequest(factory.createTListFlights());

    JAXBElement<TFlightsResponse> response =
        (JAXBElement<TFlightsResponse>) webServiceTemplate.marshalSendAndReceive(request);

    return response.getValue().getFlightNumber();
  }
}
