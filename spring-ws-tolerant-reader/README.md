# Spring WS Tolerant Reader Example

_This tutorial is also on [codenotfound.com](https://codenotfound.com/blog/spring-ws-tolerant-reader/)._

In this tutorial, you're going to learn how to apply the tolerant reader pattern to a [Spring Web Services](https://spring.io/projects/spring-ws) client and endpoint, so that they keep working when the messages they receive change. We use [Spring Boot](https://spring.io/projects/spring-boot) and [Maven](https://maven.apache.org/), and test both sides with the Spring WS test support.

Let's get started.

> [!TIP]
> If you want to learn more about Spring WS, head over to the [Spring WS tutorials page](../README.md).

## What is a Tolerant Reader?

Martin Fowler describes the [tolerant reader pattern](https://martinfowler.com/bliki/TolerantReader.html) as a way to reduce the coupling between the consumer and the provider of a service. When the service contract changes, a tolerant reader keeps working, as long as the data it needs is still there. For XML, Fowler gives three guidelines:

* Only take the elements you need.
* Make minimum assumptions about the structure.
* Wrap the data payload behind a convenient object.

In this example, the client reads the response with XPath instead of JAXB, and the endpoint reads the request with an `@XPathParam`:

```mermaid
flowchart TD
    A[OrderHistoryClient] -->|getOrderHistoryRequest, created with JAXB| B[OrderHistoryEndpoint]
    B -->|reads the userId with XPath| B
    B -->|getOrderHistoryResponse, created with JAXB| A
    A -->|reads the orderIds with XPath| C[OrderHistory with Order records]
```

## General Project Overview

Tools used:

* Spring WS 5.1 (managed by Spring Boot)
* Spring Boot 4.2
* Java 25
* Maven 3.10 (provided by the Maven wrapper)

The setup of the project is based on the [Spring WS Hello World Example](../spring-ws-hello-world/README.md), so check that tutorial for an explanation of the `pom.xml`, the code generation and the Spring Boot configuration.

Fowler uses an order history service as example, so we do the same. The `orderhistory.wsdl` defines a `getOrderHistory` operation, that takes a user ID and returns the orders of that user:

```xml
      <xsd:element name="getOrderHistoryRequest">
        <xsd:complexType>
          <xsd:sequence>
            <xsd:element name="userId" type="xsd:string" />
          </xsd:sequence>
        </xsd:complexType>
      </xsd:element>

      <xsd:element name="getOrderHistoryResponse">
        <xsd:complexType>
          <xsd:sequence>
            <xsd:element name="orderHistory" type="types:OrderHistoryType" />
          </xsd:sequence>
        </xsd:complexType>
      </xsd:element>

      <xsd:complexType name="OrderHistoryType">
        <xsd:sequence>
          <xsd:element name="orderList" type="tns:OrderListType" />
        </xsd:sequence>
      </xsd:complexType>

      <xsd:complexType name="OrderListType">
        <xsd:sequence>
          <xsd:element name="order" type="tns:OrderType"
            minOccurs="0" maxOccurs="unbounded" />
        </xsd:sequence>
      </xsd:complexType>

      <xsd:complexType name="OrderType">
        <xsd:sequence>
          <xsd:element name="orderId" type="xsd:string" />
        </xsd:sequence>
      </xsd:complexType>
```

The JAXB Maven plugin generates classes for these types in the `com.codenotfound.types.orderhistory` package.

The project has the following directory structure:

```text
spring-ws-tolerant-reader
├── .mvn/wrapper/maven-wrapper.properties
├── mvnw
├── mvnw.cmd
├── pom.xml
└── src
    ├── main
    │   ├── java/com/codenotfound
    │   │   ├── SpringWsApplication.java
    │   │   └── ws
    │   │       ├── client
    │   │       │   ├── ClientConfig.java
    │   │       │   └── OrderHistoryClient.java
    │   │       ├── endpoint
    │   │       │   └── OrderHistoryEndpoint.java
    │   │       └── model
    │   │           ├── Order.java
    │   │           └── OrderHistory.java
    │   └── resources
    │       ├── application.yml
    │       └── wsdl
    │           └── orderhistory.wsdl
    └── test
        └── java/com/codenotfound
            ├── SpringWsApplicationTest.java
            └── ws
                ├── client
                │   └── OrderHistoryClientTest.java
                └── endpoint
                    └── OrderHistoryEndpointTest.java
```

## Wrap the Data Payload Behind a Convenient Object

The client returns the order history as our own objects, instead of the generated JAXB classes. The rest of the application only depends on these objects, and not on the structure of the messages. Two records are enough:

```java
public record Order(String orderId) {
}
```

```java
public record OrderHistory(List<Order> orders) {
}
```

## Only Take the Elements You Need

The client creates the request with the generated JAXB classes. The tolerant reader pattern is about the messages you read: the request is a message that the client writes itself. A `MarshallingSource` turns the request object into XML, using the marshaller of the `WebServiceTemplate`.

Instead of unmarshalling the response, `sendSourceAndReceiveToResult()` gives it to us as a DOM tree. From this tree, we only take what we need: for each `order` element, its `orderId`. The `evaluate()` method of an `XPathExpression` calls a `NodeMapper` for each node it finds, which creates an `Order`.

The XPath expressions make minimum assumptions about the structure. `//*[local-name()='order']` finds the `order` elements anywhere in the response, and ignores their namespace. Only the names of the elements we need are fixed.

```java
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
```

> [!NOTE]
> Why not JAXB? JAXB ignores elements it doesn't know, so a new element in an order is no problem. But when the service moves the order history into a new wrapper element, JAXB returns `null` for the order history, without an error. The XPath expressions still find the orders.

On the endpoint side, an `@XPathParam` on a parameter of the handling method binds it to the result of an [XPath expression](https://docs.spring.io/spring-ws/docs/current/reference/html/#server-xpath-param) on the request. We only take the `userId`, wherever it is in the request. In a real service, the endpoint would look up the orders of the user. Here it always returns three orders.

```java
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
```

## Testing the Tolerant Reader

To check that the client and the endpoint are tolerant, we send them messages that don't match the WSDL anymore. The Spring WS test support lets us choose the exact XML of these messages. Check the [Spring WS Unit Test Example](../spring-ws-unit-test/README.md) for more on the mock server and client.

### Testing the Client

The `OrderHistoryClientTest` uses a `MockWebServiceServer` that answers with a different response in each test case:

* `testGetOrderHistory()` returns a response that matches the WSDL.
* `testGetOrderHistoryOnlyNeededElements()` returns a response in which the service added an `orderName` element to each order.
* `testGetOrderHistoryMinimumAssumptions()` returns a response in which the service moved the order history into a `newWrapper` element.

In all three cases, the client returns the same two orders:

```java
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
```

### Testing the Endpoint

The `OrderHistoryEndpointTest` does the same for the endpoint, with a `MockWebServiceClient`. It sends a request that matches the WSDL, a request with an extra `userName` element, and a request in which the `userId` is inside a `user` wrapper element. In all three cases, the endpoint answers with the same three orders:

```java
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
```

> [!NOTE]
> Spring WS does not validate the messages against the WSDL by default, which is why these requests reach the endpoint. If you add a `PayloadValidatingInterceptor`, it rejects every message that doesn't match the schema, and the endpoint is no longer tolerant.

Finally, the `SpringWsApplicationTest` starts the complete application on a free port, like in the [Hello World example](../spring-ws-hello-world/README.md#testing-the-web-service), and checks that the client receives the three orders of the endpoint over HTTP.

### Running the Tests

Open a command prompt in the project root folder and execute the following command (on Windows, use `mvnw` instead of `./mvnw`):

```bash
./mvnw test
```

The result is a successful build, in which the client finds the same orders for each response, and the endpoint finds the `userId` in each request:

```text
2026-12-15T06:42:05.344+01:00  INFO 10096 --- [io-59064-exec-1] c.c.ws.endpoint.OrderHistoryEndpoint     : Endpoint received request for userId=abc123
2026-12-15T06:42:05.371+01:00  INFO 10096 --- [           main] c.c.ws.client.OrderHistoryClient         : Client found orders=[Order[orderId=order0], Order[orderId=order1], Order[orderId=order2]] for userId=abc123
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 2.690 s -- in com.codenotfound.SpringWsApplicationTest
[INFO] Running com.codenotfound.ws.client.OrderHistoryClientTest
2026-12-15T06:42:05.571+01:00  INFO 10096 --- [           main] c.c.ws.client.OrderHistoryClient         : Client found orders=[Order[orderId=order1], Order[orderId=order2]] for userId=abc123
2026-12-15T06:42:05.585+01:00  INFO 10096 --- [           main] c.c.ws.client.OrderHistoryClient         : Client found orders=[Order[orderId=order1], Order[orderId=order2]] for userId=abc123
2026-12-15T06:42:05.597+01:00  INFO 10096 --- [           main] c.c.ws.client.OrderHistoryClient         : Client found orders=[Order[orderId=order1], Order[orderId=order2]] for userId=abc123
[INFO] Tests run: 3, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.171 s -- in com.codenotfound.ws.client.OrderHistoryClientTest
[INFO] Running com.codenotfound.ws.endpoint.OrderHistoryEndpointTest
2026-12-15T06:42:05.703+01:00  INFO 10096 --- [           main] c.c.ws.endpoint.OrderHistoryEndpoint     : Endpoint received request for userId=abc123
2026-12-15T06:42:05.718+01:00  INFO 10096 --- [           main] c.c.ws.endpoint.OrderHistoryEndpoint     : Endpoint received request for userId=abc123
2026-12-15T06:42:05.731+01:00  INFO 10096 --- [           main] c.c.ws.endpoint.OrderHistoryEndpoint     : Endpoint received request for userId=abc123
[INFO] Tests run: 3, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.134 s -- in com.codenotfound.ws.endpoint.OrderHistoryEndpointTest
[INFO]
[INFO] Results:
[INFO]
[INFO] Tests run: 7, Failures: 0, Errors: 0, Skipped: 0
[INFO]
[INFO] BUILD SUCCESS
```

In this tutorial you learned how to apply the tolerant reader pattern with Spring WS: wrap the data in your own objects, read only the elements you need with XPath, and make minimum assumptions about the structure of the messages.

Next: learn how to secure a web service with a username and password, in the [Spring WS Basic Authentication Example](../spring-ws-basic-authentication/README.md).

If you found this sample useful or have a question you would like to ask, [open an issue or start a discussion on GitHub](https://github.com/code-not-found/spring-ws/issues).
