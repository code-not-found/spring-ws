package com.codenotfound.ws;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.util.TestSocketUtils;

import com.codenotfound.ws.client.CreateOrderClient;

@SpringBootTest(webEnvironment = WebEnvironment.DEFINED_PORT)
class CreateOrderIntegrationTest {

  // a free port instead of 8080, so the test also runs when something else uses port 8080
  private static final int PORT = TestSocketUtils.findAvailableTcpPort();

  @DynamicPropertySource
  static void serverPort(DynamicPropertyRegistry registry) {
    registry.add("server.port", () -> PORT);
  }

  @Autowired
  private CreateOrderClient createOrderClient;

  @Test
  void testCreateOrder() {
    // the real client calls the real endpoint, over HTTP
    assertThat(createOrderClient.createOrder(Orders.customer(), Orders.lineItems()))
        .matches("[0-9a-f-]{36}");
  }
}
