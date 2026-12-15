package com.codenotfound;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.util.TestSocketUtils;
import org.springframework.ws.client.WebServiceTransportException;

import com.codenotfound.ws.client.TicketAgentClient;

// the client sends a different password than the one the server expects
@SpringBootTest(webEnvironment = WebEnvironment.DEFINED_PORT,
    properties = "app.ticketagent.password=wrong")
class SpringWsApplicationWrongPasswordTest {

  private static final int PORT = TestSocketUtils.findAvailableTcpPort();

  @DynamicPropertySource
  static void serverPort(DynamicPropertyRegistry registry) {
    registry.add("server.port", () -> PORT);
  }

  @Autowired
  private TicketAgentClient ticketAgentClient;

  @Test
  void testListFlightsWithWrongPassword() {
    assertThatThrownBy(() -> ticketAgentClient.listFlights())
        .isInstanceOf(WebServiceTransportException.class).hasMessage("Unauthorized [401]");
  }
}
