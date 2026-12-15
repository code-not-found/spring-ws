package com.codenotfound.ws.client;

import java.time.Duration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.http.client.HttpClientSettings;
import org.springframework.boot.webservices.client.WebServiceMessageSenderFactory;
import org.springframework.boot.webservices.client.WebServiceTemplateBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.oxm.jaxb.Jaxb2Marshaller;
import org.springframework.ws.client.core.WebServiceTemplate;

@Configuration
public class ClientConfig {

  @Bean
  Jaxb2Marshaller jaxb2Marshaller() {
    Jaxb2Marshaller jaxb2Marshaller = new Jaxb2Marshaller();
    jaxb2Marshaller.setContextPath("org.example.ticketagent");
    return jaxb2Marshaller;
  }

  @Bean
  WebServiceTemplate webServiceTemplate(WebServiceTemplateBuilder builder,
      Jaxb2Marshaller jaxb2Marshaller, @Value("${app.ticketagent.uri}") String uri,
      @Value("${app.ticketagent.connect-timeout}") Duration connectTimeout,
      @Value("${app.ticketagent.read-timeout}") Duration readTimeout) {
    HttpClientSettings settings =
        HttpClientSettings.defaults().withTimeouts(connectTimeout, readTimeout);

    return builder.setMarshaller(jaxb2Marshaller).setUnmarshaller(jaxb2Marshaller)
        .setDefaultUri(uri)
        // send the messages with an HTTP client that uses the timeouts
        .httpMessageSenderFactory(WebServiceMessageSenderFactory.http(settings)).build();
  }
}
