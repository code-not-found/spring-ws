package com.codenotfound.ws.client;

import java.math.BigInteger;
import java.util.List;

import org.example.ticketagent.ListFlightsSoapHeaders;
import org.example.ticketagent.ObjectFactory;
import org.example.ticketagent.TFlightsResponse;
import org.example.ticketagent.TListFlights;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.ws.client.core.WebServiceTemplate;
import org.springframework.ws.soap.SoapMessage;

import jakarta.xml.bind.JAXBElement;

@Component
public class TicketAgentClient {

  private static final Logger LOGGER = LoggerFactory.getLogger(TicketAgentClient.class);

  private final WebServiceTemplate webServiceTemplate;

  private final String clientId;

  public TicketAgentClient(WebServiceTemplate webServiceTemplate,
      @Value("${app.ticketagent.client-id}") String clientId) {
    this.webServiceTemplate = webServiceTemplate;
    this.clientId = clientId;
  }

  @SuppressWarnings("unchecked")
  public List<BigInteger> listFlights() {
    ObjectFactory factory = new ObjectFactory();
    JAXBElement<TListFlights> request =
        factory.createListFlightsRequest(factory.createTListFlights());

    // the SOAP header element, defined in the WSDL
    ListFlightsSoapHeaders listFlightsSoapHeaders = factory.createListFlightsSoapHeaders();
    listFlightsSoapHeaders.setClientId(clientId);
    JAXBElement<ListFlightsSoapHeaders> header =
        factory.createListFlightsSoapHeaders(listFlightsSoapHeaders);

    LOGGER.info("Client sending listFlightsRequest with clientId={}", clientId);

    JAXBElement<TFlightsResponse> response =
        (JAXBElement<TFlightsResponse>) webServiceTemplate.marshalSendAndReceive(request,
            // marshal the header element into the SOAP header, before the request is sent
            message -> webServiceTemplate.getMarshaller().marshal(header,
                ((SoapMessage) message).getSoapHeader().getResult()));

    LOGGER.info("Client received flights={}", response.getValue().getFlightNumber());
    return response.getValue().getFlightNumber();
  }
}
