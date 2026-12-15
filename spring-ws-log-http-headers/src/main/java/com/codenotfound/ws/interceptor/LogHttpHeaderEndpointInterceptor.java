package com.codenotfound.ws.interceptor;

import org.springframework.ws.context.MessageContext;
import org.springframework.ws.server.endpoint.interceptor.EndpointInterceptorAdapter;

public class LogHttpHeaderEndpointInterceptor extends EndpointInterceptorAdapter {

  @Override
  public boolean handleRequest(MessageContext messageContext, Object endpoint) {
    HttpLoggingUtils.logMessage("Server Request Message", messageContext.getRequest());
    // return true to continue processing the request
    return true;
  }

  @Override
  public boolean handleResponse(MessageContext messageContext, Object endpoint) {
    HttpLoggingUtils.logMessage("Server Response Message", messageContext.getResponse());
    return true;
  }
}
