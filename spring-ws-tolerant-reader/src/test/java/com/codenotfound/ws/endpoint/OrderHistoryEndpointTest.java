package com.codenotfound.ws.endpoint;

import static org.springframework.ws.test.server.RequestCreators.withPayload;
import static org.springframework.ws.test.server.ResponseMatchers.noFault;
import static org.springframework.ws.test.server.ResponseMatchers.payload;

import javax.xml.transform.Source;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webservices.test.autoconfigure.server.WebServiceServerTest;
import org.springframework.ws.test.server.MockWebServiceClient;
import org.springframework.xml.transform.StringSource;

@WebServiceServerTest(OrderHistoryEndpoint.class)
class OrderHistoryEndpointTest {

  private static final Source RESPONSE_PAYLOAD = new StringSource(
      "<oh:getOrderHistoryResponse xmlns:oh=\"http://codenotfound.com/types/orderhistory\">"
          + "<oh:orderHistory><oh:orderList>"
          + "<oh:order><oh:orderId>order0</oh:orderId></oh:order>"
          + "<oh:order><oh:orderId>order1</oh:orderId></oh:order>"
          + "<oh:order><oh:orderId>order2</oh:orderId></oh:order>"
          + "</oh:orderList></oh:orderHistory>"
          + "</oh:getOrderHistoryResponse>");

  @Autowired
  private MockWebServiceClient mockWebServiceClient;

  @Test
  void testGetOrderHistory() {
    Source requestPayload = new StringSource(
        "<oh:getOrderHistoryRequest xmlns:oh=\"http://codenotfound.com/types/orderhistory\">"
            + "<oh:userId>abc123</oh:userId>"
            + "</oh:getOrderHistoryRequest>");

    mockWebServiceClient.sendRequest(withPayload(requestPayload)).andExpect(noFault())
        .andExpect(payload(RESPONSE_PAYLOAD));
  }

  @Test
  void testGetOrderHistoryOnlyNeededElements() {
    // the client added a userName element
    Source requestPayload = new StringSource(
        "<oh:getOrderHistoryRequest xmlns:oh=\"http://codenotfound.com/types/orderhistory\">"
            + "<oh:userId>abc123</oh:userId><oh:userName>Jane Doe</oh:userName>"
            + "</oh:getOrderHistoryRequest>");

    mockWebServiceClient.sendRequest(withPayload(requestPayload)).andExpect(noFault())
        .andExpect(payload(RESPONSE_PAYLOAD));
  }

  @Test
  void testGetOrderHistoryMinimumAssumptions() {
    // the client moved the userId into a wrapper element
    Source requestPayload = new StringSource(
        "<oh:getOrderHistoryRequest xmlns:oh=\"http://codenotfound.com/types/orderhistory\">"
            + "<oh:user><oh:userId>abc123</oh:userId></oh:user>"
            + "</oh:getOrderHistoryRequest>");

    mockWebServiceClient.sendRequest(withPayload(requestPayload)).andExpect(noFault())
        .andExpect(payload(RESPONSE_PAYLOAD));
  }
}
