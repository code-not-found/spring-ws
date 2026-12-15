package com.codenotfound.ws.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ws.client.core.WebServiceTemplate;

import com.codenotfound.types.order.Order;
import com.codenotfound.types.order.OrderConfirmation;
import com.codenotfound.ws.Orders;

@ExtendWith(MockitoExtension.class)
class CreateOrderClientTest {

  @Mock
  private WebServiceTemplate webServiceTemplate;

  @InjectMocks
  private CreateOrderClient createOrderClient;

  @Test
  void testCreateOrder() {
    OrderConfirmation orderConfirmation = new OrderConfirmation();
    orderConfirmation.setConfirmationId("1234");
    when(webServiceTemplate.marshalSendAndReceive(any())).thenReturn(orderConfirmation);

    assertThat(createOrderClient.createOrder(Orders.customer(), Orders.lineItems()))
        .isEqualTo("1234");

    // check the order that the client passed to the template
    ArgumentCaptor<Order> order = ArgumentCaptor.forClass(Order.class);
    verify(webServiceTemplate).marshalSendAndReceive(order.capture());
    assertThat(order.getValue().getCustomer().getLastName()).isEqualTo("Doe");
  }
}
