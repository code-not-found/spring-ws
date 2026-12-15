package com.codenotfound;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigInteger;

import javax.net.ssl.SSLHandshakeException;

import org.example.ticketagent.ObjectFactory;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.oxm.jaxb.Jaxb2Marshaller;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.util.TestSocketUtils;
import org.springframework.ws.client.WebServiceIOException;
import org.springframework.ws.client.core.WebServiceTemplate;

import com.codenotfound.ws.client.TicketAgentClient;

@SpringBootTest(webEnvironment = WebEnvironment.DEFINED_PORT)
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
  private Jaxb2Marshaller jaxb2Marshaller;

  @Test
  void testListFlights() {
    assertThat(ticketAgentClient.listFlights()).containsExactly(BigInteger.valueOf(101));
  }

  @Test
  void testListFlightsWithoutTrustStore() {
    // a WebServiceTemplate with the default trust store of the JDK
    WebServiceTemplate webServiceTemplate = new WebServiceTemplate(jaxb2Marshaller);
    ObjectFactory factory = new ObjectFactory();

    assertThatThrownBy(() -> webServiceTemplate.marshalSendAndReceive(
        "https://localhost:" + PORT + "/codenotfound/ws/ticketagent",
        factory.createListFlightsRequest(factory.createTListFlights())))
        .isInstanceOf(WebServiceIOException.class).cause()
        .isInstanceOf(SSLHandshakeException.class);
  }
}
