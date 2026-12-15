package com.codenotfound.ws.endpoint;

import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ws.server.endpoint.annotation.Endpoint;
import org.springframework.ws.server.endpoint.annotation.PayloadRoot;
import org.springframework.ws.server.endpoint.annotation.RequestPayload;
import org.springframework.ws.server.endpoint.annotation.ResponsePayload;

import com.codenotfound.types.order.Order;
import com.codenotfound.types.order.OrderConfirmation;

@Endpoint
public class CreateOrderEndpoint {

  private static final String NAMESPACE_URI = "http://codenotfound.com/types/order";

  private static final Logger LOGGER = LoggerFactory.getLogger(CreateOrderEndpoint.class);

  @PayloadRoot(namespace = NAMESPACE_URI, localPart = "order")
  @ResponsePayload
  public OrderConfirmation createOrder(@RequestPayload Order request) {
    LOGGER.info("Endpoint received order for customer[firstName={},lastName={}]",
        request.getCustomer().getFirstName(), request.getCustomer().getLastName());

    // processing the order is left out of this example
    OrderConfirmation response = new OrderConfirmation();
    response.setConfirmationId(UUID.randomUUID().toString());

    LOGGER.info("Endpoint sending confirmationId='{}'", response.getConfirmationId());
    return response;
  }
}
