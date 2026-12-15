package com.codenotfound.ws.endpoint;

import java.util.List;

import org.springframework.context.annotation.Configuration;
import org.springframework.ws.config.annotation.WsConfigurer;
import org.springframework.ws.server.EndpointInterceptor;

import com.codenotfound.ws.interceptor.LogHttpHeaderEndpointInterceptor;

@Configuration
public class WebServiceConfig implements WsConfigurer {

  @Override
  public void addInterceptors(List<EndpointInterceptor> interceptors) {
    // register the interceptor for all endpoints
    interceptors.add(new LogHttpHeaderEndpointInterceptor());
  }
}
