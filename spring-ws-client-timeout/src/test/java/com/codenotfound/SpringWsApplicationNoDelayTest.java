package com.codenotfound;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigInteger;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.util.TestSocketUtils;

import com.codenotfound.ws.client.TicketAgentClient;

// the endpoint answers right away, well within the timeout
@SpringBootTest(webEnvironment = WebEnvironment.DEFINED_PORT,
    properties = "app.ticketagent.delay=0s")
class SpringWsApplicationNoDelayTest {

  private static final int PORT = TestSocketUtils.findAvailableTcpPort();

  @DynamicPropertySource
  static void serverPort(DynamicPropertyRegistry registry) {
    registry.add("server.port", () -> PORT);
  }

  @Autowired
  private TicketAgentClient ticketAgentClient;

  @Test
  void testListFlights() {
    assertThat(ticketAgentClient.listFlights()).containsExactly(BigInteger.valueOf(101));
  }
}
