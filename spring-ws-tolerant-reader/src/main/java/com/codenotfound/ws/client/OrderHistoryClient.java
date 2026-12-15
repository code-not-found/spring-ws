package com.codenotfound.ws.client;

import java.util.List;

import javax.xml.transform.Source;
import javax.xml.transform.dom.DOMResult;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.oxm.support.MarshallingSource;
import org.springframework.stereotype.Component;
import org.springframework.ws.client.core.WebServiceTemplate;
import org.springframework.xml.xpath.XPathExpression;
import org.springframework.xml.xpath.XPathExpressionFactory;

import com.codenotfound.types.orderhistory.GetOrderHistoryRequest;
import com.codenotfound.types.orderhistory.ObjectFactory;
import com.codenotfound.ws.model.Order;
import com.codenotfound.ws.model.OrderHistory;

@Component
public class OrderHistoryClient {

  private static final Logger LOGGER = LoggerFactory.getLogger(OrderHistoryClient.class);

  // all 'order' elements, wherever they are in the response and whatever their namespace
  private static final XPathExpression ORDER_XPATH =
      XPathExpressionFactory.createXPathExpression("//*[local-name()='order']");

  // the 'orderId' element anywhere below an 'order' element
  private static final XPathExpression ORDER_ID_XPATH =
      XPathExpressionFactory.createXPathExpression(".//*[local-name()='orderId']");

  private final WebServiceTemplate webServiceTemplate;

  public OrderHistoryClient(WebServiceTemplate webServiceTemplate) {
    this.webServiceTemplate = webServiceTemplate;
  }

  public OrderHistory getOrderHistory(String userId) {
    // create the request with the generated JAXB classes: the client writes this message
    GetOrderHistoryRequest request = new ObjectFactory().createGetOrderHistoryRequest();
    request.setUserId(userId);
    Source requestPayload = new MarshallingSource(webServiceTemplate.getMarshaller(), request);

    // receive the response as a DOM tree, instead of unmarshalling it
    DOMResult responsePayload = new DOMResult();
    webServiceTemplate.sendSourceAndReceiveToResult(requestPayload, responsePayload);

    // only take the elements we need: the orderId of each order
    List<Order> orders = ORDER_XPATH.evaluate(responsePayload.getNode(),
        (node, nodeNum) -> new Order(ORDER_ID_XPATH.evaluateAsString(node)));

    LOGGER.info("Client found orders={} for userId={}", orders, userId);
    return new OrderHistory(orders);
  }
}
