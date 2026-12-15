package com.codenotfound.ws;

import java.math.BigInteger;

import com.codenotfound.types.order.CustomerType;
import com.codenotfound.types.order.LineItemType;
import com.codenotfound.types.order.LineItemsType;
import com.codenotfound.types.order.Order;
import com.codenotfound.types.order.ProductType;

/**
 * Test data shared by the tests.
 */
public final class Orders {

  private Orders() {}

  public static CustomerType customer() {
    CustomerType customer = new CustomerType();
    customer.setFirstName("Jane");
    customer.setLastName("Doe");
    return customer;
  }

  public static LineItemsType lineItems() {
    ProductType product = new ProductType();
    product.setId("2");
    product.setName("superman action figure");

    LineItemType lineItem = new LineItemType();
    lineItem.setProduct(product);
    lineItem.setQuantity(BigInteger.ONE);

    LineItemsType lineItems = new LineItemsType();
    lineItems.getLineItem().add(lineItem);
    return lineItems;
  }

  public static Order order() {
    Order order = new Order();
    order.setCustomer(customer());
    order.setLineItems(lineItems());
    return order;
  }
}
