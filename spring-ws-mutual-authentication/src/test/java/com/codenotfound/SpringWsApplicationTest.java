package com.codenotfound;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigInteger;

import javax.net.ssl.SSLHandshakeException;

import org.example.ticketagent.ObjectFactory;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.http.client.HttpClientSettings;
import org.springframework.boot.ssl.SslBundles;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.webservices.client.WebServiceMessageSenderFactory;
import org.springframework.boot.webservices.client.WebServiceTemplateBuilder;
import org.springframework.oxm.jaxb.Jaxb2Marshaller;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.util.TestSocketUtils;
import org.springframework.ws.client.WebServiceIOException;
import org.springframework.ws.client.core.WebServiceTemplate;

import com.codenotfound.ws.client.TicketAgentClient;

// an extra SSL bundle with only the trust store of the client: no client certificate
@SpringBootTest(webEnvironment = WebEnvironment.DEFINED_PORT,
    properties = {
        "spring.ssl.bundle.jks.no-client-certificate.truststore.location=classpath:ssl/client-truststore.p12",
        "spring.ssl.bundle.jks.no-client-certificate.truststore.password=client-truststore-p455w0rd",
        "spring.ssl.bundle.jks.no-client-certificate.truststore.type=PKCS12"})
class SpringWsApplicationTest {

  // a free port instead of 8443, so the test also runs when something else uses port 8443
  private static final int PORT = TestSocketUtils.findAvailableTcpPort();

  @DynamicPropertySource
  static void serverPort(DynamicPropertyRegistry registry) {
    registry.add("server.port", () -> PORT);
  }

  @Autowired
  private TicketAgentClient ticketAgentClient;

  @Autowired
  private WebServiceTemplateBuilder webServiceTemplateBuilder;

  @Autowired
  private SslBundles sslBundles;

  @Autowired
  private Jaxb2Marshaller jaxb2Marshaller;

  @Test
  void testListFlights() {
    assertThat(ticketAgentClient.listFlights()).containsExactly(BigInteger.valueOf(101));
  }

  @Test
  void testListFlightsWithoutClientCertificate() {
    // a client that trusts the server, but has no certificate of its own
    HttpClientSettings settings =
        HttpClientSettings.ofSslBundle(sslBundles.getBundle("no-client-certificate"));
    WebServiceTemplate webServiceTemplate = webServiceTemplateBuilder
        .setMarshaller(jaxb2Marshaller).setUnmarshaller(jaxb2Marshaller)
        .httpMessageSenderFactory(WebServiceMessageSenderFactory.http(settings)).build();
    ObjectFactory factory = new ObjectFactory();

    assertThatThrownBy(() -> webServiceTemplate.marshalSendAndReceive(
        "https://localhost:" + PORT + "/codenotfound/ws/ticketagent",
        factory.createListFlightsRequest(factory.createTListFlights())))
        .isInstanceOf(WebServiceIOException.class).cause()
        // the server refuses the TLS handshake
        .isInstanceOf(SSLHandshakeException.class);
  }
}
