package com.codenotfound.ws.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.ws.test.client.RequestMatchers.payload;
import static org.springframework.ws.test.client.ResponseCreators.withPayload;

import javax.xml.transform.Source;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webservices.test.autoconfigure.client.WebServiceClientTest;
import org.springframework.context.annotation.Import;
import org.springframework.ws.test.client.MockWebServiceServer;
import org.springframework.xml.transform.StringSource;

import com.codenotfound.ws.model.Order;

@WebServiceClientTest(OrderHistoryClient.class)
@Import(ClientConfig.class)
class OrderHistoryClientTest {

  private static final Source REQUEST_PAYLOAD = new StringSource(
      "<oh:getOrderHistoryRequest xmlns:oh=\"http://codenotfound.com/types/orderhistory\">"
          + "<oh:userId>abc123</oh:userId>"
          + "</oh:getOrderHistoryRequest>");

  @Autowired
  private OrderHistoryClient orderHistoryClient;

  @Autowired
  private MockWebServiceServer mockWebServiceServer;

  @AfterEach
  void verify() {
    mockWebServiceServer.verify();
  }

  @Test
  void testGetOrderHistory() {
    Source responsePayload = new StringSource(
        "<oh:getOrderHistoryResponse xmlns:oh=\"http://codenotfound.com/types/orderhistory\">"
            + "<oh:orderHistory><oh:orderList>"
            + "<oh:order><oh:orderId>order1</oh:orderId></oh:order>"
            + "<oh:order><oh:orderId>order2</oh:orderId></oh:order>"
            + "</oh:orderList></oh:orderHistory>"
            + "</oh:getOrderHistoryResponse>");
    mockWebServiceServer.expect(payload(REQUEST_PAYLOAD)).andRespond(withPayload(responsePayload));

    assertThat(orderHistoryClient.getOrderHistory("abc123").orders())
        .containsExactly(new Order("order1"), new Order("order2"));
  }

  @Test
  void testGetOrderHistoryOnlyNeededElements() {
    // the service added an orderName element to each order
    Source responsePayload = new StringSource(
        "<oh:getOrderHistoryResponse xmlns:oh=\"http://codenotfound.com/types/orderhistory\">"
            + "<oh:orderHistory><oh:orderList>"
            + "<oh:order><oh:orderId>order1</oh:orderId><oh:orderName>book</oh:orderName></oh:order>"
            + "<oh:order><oh:orderId>order2</oh:orderId><oh:orderName>pen</oh:orderName></oh:order>"
            + "</oh:orderList></oh:orderHistory>"
            + "</oh:getOrderHistoryResponse>");
    mockWebServiceServer.expect(payload(REQUEST_PAYLOAD)).andRespond(withPayload(responsePayload));

    assertThat(orderHistoryClient.getOrderHistory("abc123").orders())
        .containsExactly(new Order("order1"), new Order("order2"));
  }

  @Test
  void testGetOrderHistoryMinimumAssumptions() {
    // the service moved the order history into a new wrapper element
    Source responsePayload = new StringSource(
        "<oh:getOrderHistoryResponse xmlns:oh=\"http://codenotfound.com/types/orderhistory\">"
            + "<oh:newWrapper><oh:orderHistory><oh:orderList>"
            + "<oh:order><oh:orderId>order1</oh:orderId></oh:order>"
            + "<oh:order><oh:orderId>order2</oh:orderId></oh:order>"
            + "</oh:orderList></oh:orderHistory></oh:newWrapper>"
            + "</oh:getOrderHistoryResponse>");
    mockWebServiceServer.expect(payload(REQUEST_PAYLOAD)).andRespond(withPayload(responsePayload));

    assertThat(orderHistoryClient.getOrderHistory("abc123").orders())
        .containsExactly(new Order("order1"), new Order("order2"));
  }
}
