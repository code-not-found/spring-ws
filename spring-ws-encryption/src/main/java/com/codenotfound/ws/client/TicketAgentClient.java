package com.codenotfound.ws.client;

import java.math.BigInteger;
import java.time.LocalDate;
import java.util.List;

import javax.xml.datatype.DatatypeFactory;

import org.example.ticketagent.ObjectFactory;
import org.example.ticketagent.TFlightsResponse;
import org.example.ticketagent.TListFlights;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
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
  public List<BigInteger> listFlights(String startCity, String endCity, LocalDate travelDate) {
    ObjectFactory factory = new ObjectFactory();
    TListFlights tListFlights = factory.createTListFlights();
    tListFlights.setStartCity(startCity);
    tListFlights.setEndCity(endCity);
    tListFlights.setTravelDate(
        DatatypeFactory.newDefaultInstance().newXMLGregorianCalendar(travelDate.toString()));

    JAXBElement<TFlightsResponse> response =
        (JAXBElement<TFlightsResponse>) webServiceTemplate
            .marshalSendAndReceive(factory.createListFlightsRequest(tListFlights));

    LOGGER.info("Client received flights={}", response.getValue().getFlightNumber());
    return response.getValue().getFlightNumber();
  }
}
