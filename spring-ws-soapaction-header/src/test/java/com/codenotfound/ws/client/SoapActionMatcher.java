package com.codenotfound.ws.client;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;

import org.springframework.ws.WebServiceMessage;
import org.springframework.ws.soap.SoapMessage;
import org.springframework.ws.soap.support.SoapUtils;
import org.springframework.ws.test.client.RequestMatcher;

public class SoapActionMatcher implements RequestMatcher {

  private final String expectedSoapAction;

  public SoapActionMatcher(String expectedSoapAction) {
    // a SOAPAction is sent between double quotes
    this.expectedSoapAction = SoapUtils.escapeAction(expectedSoapAction);
  }

  @Override
  public void match(URI uri, WebServiceMessage request) {
    assertThat(request).isInstanceOf(SoapMessage.class);
    assertThat(((SoapMessage) request).getSoapAction()).isEqualTo(expectedSoapAction);
  }
}
