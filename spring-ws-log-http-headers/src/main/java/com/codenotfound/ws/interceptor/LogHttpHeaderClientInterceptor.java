package com.codenotfound.ws.interceptor;

import org.springframework.ws.client.support.interceptor.ClientInterceptorAdapter;
import org.springframework.ws.context.MessageContext;

public class LogHttpHeaderClientInterceptor extends ClientInterceptorAdapter {

  @Override
  public boolean handleRequest(MessageContext messageContext) {
    HttpLoggingUtils.logMessage("Client Request Message", messageContext.getRequest());
    // return true to continue processing the request
    return true;
  }

  @Override
  public boolean handleResponse(MessageContext messageContext) {
    HttpLoggingUtils.logMessage("Client Response Message", messageContext.getResponse());
    return true;
  }
}
