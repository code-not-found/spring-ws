package com.codenotfound.ws.endpoint;

import java.math.BigInteger;
import java.security.cert.X509Certificate;

import org.example.ticketagent.ObjectFactory;
import org.example.ticketagent.TFlightsResponse;
import org.example.ticketagent.TListFlights;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ws.server.endpoint.annotation.Endpoint;
import org.springframework.ws.server.endpoint.annotation.PayloadRoot;
import org.springframework.ws.server.endpoint.annotation.RequestPayload;
import org.springframework.ws.server.endpoint.annotation.ResponsePayload;
import org.springframework.ws.transport.context.TransportContextHolder;
import org.springframework.ws.transport.http.HttpServletConnection;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.xml.bind.JAXBElement;

@Endpoint
public class TicketAgentEndpoint {

  private static final Logger LOGGER = LoggerFactory.getLogger(TicketAgentEndpoint.class);

  @PayloadRoot(namespace = "http://example.org/TicketAgent.xsd", localPart = "listFlightsRequest")
  @ResponsePayload
  public JAXBElement<TFlightsResponse> listFlights(
      @RequestPayload JAXBElement<TListFlights> request) {
    // the servlet container puts the certificate chain of the client in a request attribute
    HttpServletRequest httpServletRequest =
        ((HttpServletConnection) TransportContextHolder.getTransportContext().getConnection())
            .getHttpServletRequest();
    X509Certificate[] certificates = (X509Certificate[]) httpServletRequest
        .getAttribute("jakarta.servlet.request.X509Certificate");
    LOGGER.info("Endpoint called by client={}", certificates[0].getSubjectX500Principal());

    ObjectFactory factory = new ObjectFactory();
    TFlightsResponse tFlightsResponse = factory.createTFlightsResponse();
    tFlightsResponse.getFlightNumber().add(BigInteger.valueOf(101));

    return factory.createListFlightsResponse(tFlightsResponse);
  }
}
