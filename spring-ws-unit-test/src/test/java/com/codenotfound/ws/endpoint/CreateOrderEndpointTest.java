package com.codenotfound.ws.endpoint;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import com.codenotfound.ws.Orders;

class CreateOrderEndpointTest {

  // a plain Java object: no Spring, no XML, no web server
  private final CreateOrderEndpoint createOrderEndpoint = new CreateOrderEndpoint();

  @Test
  void testCreateOrder() {
    assertThat(createOrderEndpoint.createOrder(Orders.order()).getConfirmationId()).isNotBlank();
  }
}
