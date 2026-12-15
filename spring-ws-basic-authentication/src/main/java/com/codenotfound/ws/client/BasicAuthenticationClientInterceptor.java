package com.codenotfound.ws.client;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import org.springframework.http.HttpHeaders;
import org.springframework.ws.client.WebServiceIOException;
import org.springframework.ws.client.support.interceptor.ClientInterceptorAdapter;
import org.springframework.ws.context.MessageContext;
import org.springframework.ws.transport.HeadersAwareSenderWebServiceConnection;
import org.springframework.ws.transport.context.TransportContextHolder;

public class BasicAuthenticationClientInterceptor extends ClientInterceptorAdapter {

  private final String authorization;

  public BasicAuthenticationClientInterceptor(String username, String password) {
    // "Basic " followed by the Base64 encoded "username:password"
    this.authorization =
        "Basic " + HttpHeaders.encodeBasicAuth(username, password, StandardCharsets.UTF_8);
  }

  @Override
  public boolean handleRequest(MessageContext messageContext) {
    // the connection over which the WebServiceTemplate sends the current request
    if (TransportContextHolder.getTransportContext()
        .getConnection() instanceof HeadersAwareSenderWebServiceConnection connection) {
      try {
        connection.addRequestHeader(HttpHeaders.AUTHORIZATION, authorization);
      } catch (IOException e) {
        throw new WebServiceIOException("Unable to add the Authorization header", e);
      }
    }
    return true;
  }
}
