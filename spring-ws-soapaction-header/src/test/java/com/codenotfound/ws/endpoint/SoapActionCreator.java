package com.codenotfound.ws.endpoint;

import java.io.IOException;

import javax.xml.transform.Source;

import org.springframework.ws.WebServiceMessage;
import org.springframework.ws.WebServiceMessageFactory;
import org.springframework.ws.soap.SoapMessage;
import org.springframework.ws.test.server.RequestCreator;
import org.springframework.ws.test.server.RequestCreators;

public class SoapActionCreator implements RequestCreator {

  private final RequestCreator payloadCreator;

  private final String soapAction;

  public SoapActionCreator(Source payload, String soapAction) {
    this.payloadCreator = RequestCreators.withPayload(payload);
    this.soapAction = soapAction;
  }

  @Override
  public WebServiceMessage createRequest(WebServiceMessageFactory messageFactory)
      throws IOException {
    SoapMessage request = (SoapMessage) payloadCreator.createRequest(messageFactory);
    request.setSoapAction(soapAction);
    return request;
  }
}
