package com.codenotfound.ws.endpoint;

import java.util.List;

import org.springframework.boot.ssl.SslBundles;
import org.springframework.context.annotation.Configuration;
import org.springframework.ws.config.annotation.WsConfigurer;
import org.springframework.ws.server.EndpointInterceptor;

import com.codenotfound.ws.security.EncryptionInterceptorFactory;

@Configuration
public class WebServiceConfig implements WsConfigurer {

  private final SslBundles sslBundles;

  public WebServiceConfig(SslBundles sslBundles) {
    this.sslBundles = sslBundles;
  }

  @Override
  public void addInterceptors(List<EndpointInterceptor> interceptors) {
    // decrypt the requests, and encrypt the content of the responses for the client
    interceptors.add(EncryptionInterceptorFactory.create(sslBundles.getBundle("server"), "client",
        "{Content}{http://example.org/TicketAgent.xsd}listFlightsResponse"));
  }
}
