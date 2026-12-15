package com.codenotfound.ws.client;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.ws.client.core.WebServiceTemplate;

import com.codenotfound.types.order.CustomerType;
import com.codenotfound.types.order.LineItemsType;
import com.codenotfound.types.order.Order;
import com.codenotfound.types.order.OrderConfirmation;

@Component
public class CreateOrderClient {

  private static final Logger LOGGER = LoggerFactory.getLogger(CreateOrderClient.class);

  private final WebServiceTemplate webServiceTemplate;

  public CreateOrderClient(WebServiceTemplate webServiceTemplate) {
    this.webServiceTemplate = webServiceTemplate;
  }

  public String createOrder(CustomerType customer, LineItemsType lineItems) {
    Order order = new Order();
    order.setCustomer(customer);
    order.setLineItems(lineItems);

    LOGGER.info("Client sending order for customer[firstName={},lastName={}]",
        customer.getFirstName(), customer.getLastName());

    OrderConfirmation orderConfirmation =
        (OrderConfirmation) webServiceTemplate.marshalSendAndReceive(order);

    LOGGER.info("Client received confirmationId='{}'", orderConfirmation.getConfirmationId());
    return orderConfirmation.getConfirmationId();
  }
}
