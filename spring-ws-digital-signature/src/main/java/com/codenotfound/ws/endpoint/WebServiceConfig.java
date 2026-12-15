package com.codenotfound.ws.endpoint;

import java.util.List;

import org.springframework.boot.ssl.SslBundles;
import org.springframework.context.annotation.Configuration;
import org.springframework.ws.config.annotation.WsConfigurer;
import org.springframework.ws.server.EndpointInterceptor;

import com.codenotfound.ws.security.SignatureInterceptorFactory;

@Configuration
public class WebServiceConfig implements WsConfigurer {

  private final SslBundles sslBundles;

  public WebServiceConfig(SslBundles sslBundles) {
    this.sslBundles = sslBundles;
  }

  @Override
  public void addInterceptors(List<EndpointInterceptor> interceptors) {
    // check the signature of the requests and sign the responses
    interceptors.add(SignatureInterceptorFactory.create(sslBundles.getBundle("server")));
  }
}
