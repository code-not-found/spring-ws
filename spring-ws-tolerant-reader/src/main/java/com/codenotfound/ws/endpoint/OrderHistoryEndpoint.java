package com.codenotfound.ws.endpoint;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ws.server.endpoint.annotation.Endpoint;
import org.springframework.ws.server.endpoint.annotation.PayloadRoot;
import org.springframework.ws.server.endpoint.annotation.ResponsePayload;
import org.springframework.ws.server.endpoint.annotation.XPathParam;

import com.codenotfound.types.orderhistory.GetOrderHistoryResponse;
import com.codenotfound.types.orderhistory.ObjectFactory;
import com.codenotfound.types.orderhistory.OrderHistoryType;
import com.codenotfound.types.orderhistory.OrderListType;
import com.codenotfound.types.orderhistory.OrderType;

@Endpoint
public class OrderHistoryEndpoint {

  private static final Logger LOGGER = LoggerFactory.getLogger(OrderHistoryEndpoint.class);

  @PayloadRoot(namespace = "http://codenotfound.com/types/orderhistory",
      localPart = "getOrderHistoryRequest")
  @ResponsePayload
  public GetOrderHistoryResponse getOrderHistory(
      // only take the userId, wherever it is in the request
      @XPathParam("//*[local-name()='userId']") String userId) {
    LOGGER.info("Endpoint received request for userId={}", userId);

    // a real service would look up the orders of the user
    ObjectFactory factory = new ObjectFactory();
    OrderListType orderList = factory.createOrderListType();
    for (int i = 0; i < 3; i++) {
      OrderType order = factory.createOrderType();
      order.setOrderId("order" + i);
      orderList.getOrder().add(order);
    }

    OrderHistoryType orderHistory = factory.createOrderHistoryType();
    orderHistory.setOrderList(orderList);

    GetOrderHistoryResponse response = factory.createGetOrderHistoryResponse();
    response.setOrderHistory(orderHistory);
    return response;
  }
}
