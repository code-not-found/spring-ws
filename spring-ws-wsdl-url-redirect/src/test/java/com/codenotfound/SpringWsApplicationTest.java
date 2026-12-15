package com.codenotfound;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpClient;
import java.net.http.HttpClient.Redirect;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.util.TestSocketUtils;
import org.springframework.web.client.RestClient;

import com.codenotfound.ws.client.HelloWorldClient;

@SpringBootTest(webEnvironment = WebEnvironment.DEFINED_PORT)
class SpringWsApplicationTest {

  // a free port instead of 8080, so the test also runs when something else uses port 8080
  private static final int PORT = TestSocketUtils.findAvailableTcpPort();

  @DynamicPropertySource
  static void serverPort(DynamicPropertyRegistry registry) {
    registry.add("server.port", () -> PORT);
  }

  @Autowired
  private HelloWorldClient helloWorldClient;

  @Value("${app.helloworld.uri}")
  private String uri;

  @Test
  void testSayHello() {
    assertThat(helloWorldClient.sayHello("John", "Doe")).isEqualTo("Hello John Doe!");
  }

  @ParameterizedTest
  @ValueSource(strings = {"wsdl", "WSDL"})
  void testWsdlUrlIsRedirected(String query) {
    ResponseEntity<Void> response =
        restClient(Redirect.NEVER).get().uri(uri + "?" + query).retrieve().toBodilessEntity();

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FOUND);
    assertThat(response.getHeaders().getLocation())
        .hasToString("/codenotfound/ws/helloworld.wsdl");
  }

  @Test
  void testWsdlIsAvailableAtWsdlUrl() {
    String wsdl = restClient(Redirect.NORMAL).get().uri(uri + "?wsdl").retrieve().body(String.class);

    assertThat(wsdl).contains("<wsdl:service name=\"HelloWorld_Service\">");
  }

  private static RestClient restClient(Redirect redirect) {
    HttpClient httpClient = HttpClient.newBuilder().followRedirects(redirect).build();
    return RestClient.builder().requestFactory(new JdkClientHttpRequestFactory(httpClient)).build();
  }
}
