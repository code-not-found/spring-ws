# Spring WS Unit Test Example

_This tutorial is also on [codenotfound.com](https://codenotfound.com/blog/spring-ws-unit-test/)._

In this tutorial, you're going to learn how to test a [Spring Web Services](https://spring.io/projects/spring-ws) client and endpoint, from fast unit tests with [Mockito](https://site.mockito.org/) to the test support that comes with Spring WS, and finally with an end-to-end integration test. We use [Spring Boot](https://spring.io/projects/spring-boot) and [Maven](https://maven.apache.org/).

Let's get started.

> [!TIP]
> If you want to learn more about Spring WS, head over to the [Spring WS tutorials page](../README.md).

## Five Ways to Test a Web Service

[Unit testing](https://en.wikipedia.org/wiki/Unit_testing) means testing individual units of source code in isolation, to determine whether they work as intended. For a web service, the question is how much of the stack to include in a test: only our own Java code, also the XML marshalling, or the complete HTTP round trip. Each step adds confidence, but also makes the tests slower and harder to pinpoint. That is why you usually combine them, with many small tests and a few big ones (the [test pyramid](https://martinfowler.com/articles/practical-test-pyramid.html)).

This example contains one test for each level:

| Test class | What it tests | Spring | XML | HTTP |
| --- | --- | --- | --- | --- |
| `CreateOrderEndpointTest` | The endpoint method, as a plain Java object | No | No | No |
| `CreateOrderClientTest` | The client, with a Mockito mock of the `WebServiceTemplate` | No | No | No |
| `CreateOrderClientMockServerTest` | The client and the XML request it sends, against a Spring WS mock server | Yes | Yes | No |
| `CreateOrderEndpointMockClientTest` | The endpoint and the XML response it returns, called by a Spring WS mock client | Yes | Yes | No |
| `CreateOrderIntegrationTest` | Client and endpoint together, over HTTP | Yes | Yes | Yes |

```mermaid
flowchart TD
    A[CreateOrderEndpointTest and CreateOrderClientTest: plain Java] --> B[CreateOrderClientMockServerTest and CreateOrderEndpointMockClientTest: Spring WS test support]
    B --> C[CreateOrderIntegrationTest: client and endpoint over HTTP]
```

## General Project Overview

Tools used:

* Spring WS 5.1 (managed by Spring Boot)
* Spring Boot 4.2
* Java 25
* Maven 3.10 (provided by the Maven wrapper)

The setup of the project is based on the [Spring WS Hello World Example](../spring-ws-hello-world/README.md), so check that tutorial for an explanation of the `pom.xml`, the code generation and the Spring Boot configuration. The test libraries come with the `spring-boot-starter-webservices-test` dependency: JUnit, AssertJ, Mockito, and the Spring WS test support (`spring-ws-test`).

Instead of the Hello World WSDL, we use an `order.wsdl` that is closer to a real-life service. The client sends an `order` with customer information and a list of line items. The endpoint answers with an `orderConfirmation` that contains a confirmation identifier, which allows tracking the order:

```xml
            <xsd:element name="order">
                <xsd:complexType>
                    <xsd:sequence>
                        <xsd:element name="customer" type="tns:customerType" />
                        <xsd:element name="lineItems"
                            type="tns:lineItemsType" />
                    </xsd:sequence>
                </xsd:complexType>
            </xsd:element>

            <xsd:element name="orderConfirmation">
                <xsd:complexType>
                    <xsd:sequence>
                        <xsd:element name="confirmationId"
                            type="xsd:string" />
                    </xsd:sequence>
                </xsd:complexType>
            </xsd:element>
```

```text
spring-ws-unit-test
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
    │   │       │   └── CreateOrderClient.java
    │   │       └── endpoint
    │   │           └── CreateOrderEndpoint.java
    │   └── resources
    │       ├── application.yml
    │       └── wsdl
    │           └── order.wsdl
    └── test
        └── java/com/codenotfound/ws
            ├── CreateOrderIntegrationTest.java
            ├── Orders.java
            ├── client
            │   ├── CreateOrderClientMockServerTest.java
            │   └── CreateOrderClientTest.java
            └── endpoint
                ├── CreateOrderEndpointMockClientTest.java
                └── CreateOrderEndpointTest.java
```

## The Code Under Test

The `CreateOrderEndpoint` receives an `Order`, and returns an `OrderConfirmation` with a random UUID as confirmation identifier. Processing the order is left out of this example.

```java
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
```

The `CreateOrderClient` creates an `Order` from a customer and line items, sends it with the `WebServiceTemplate`, and returns the confirmation identifier. The template is created in a `ClientConfig`, exactly like in the Hello World example, with the address from the `app.order.uri` property.

```java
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
```

The tests share their test data through an `Orders` class, with static methods that create a customer (Jane Doe), line items (one superman action figure) and an order.

## 1. Unit Testing the Endpoint

As the endpoint is a plain Java object, the simplest test creates it with `new`, and calls the method directly. There is no Spring, no XML and no web server involved, so the test runs in milliseconds. As the confirmation identifier is random, we check that it is not blank.

```java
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
```

## 2. Unit Testing the Client with Mockito

The client depends on the `WebServiceTemplate`, which sends the request over the network. In a unit test, we replace it with a mock: an object that returns what we tell it to, and records how it was called.

The `MockitoExtension` creates the `@Mock` template and injects it into the `@InjectMocks` client, through its constructor. We tell the mock to return an `OrderConfirmation` with identifier `1234`, and check that the client returns it. With an `ArgumentCaptor`, we also check the `Order` that the client passed to the template.

```java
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
```

> [!NOTE]
> These two tests check our Java code, but not the XML: a wrong JAXB context path or a namespace mistake would go unnoticed. That is what the next tests are for.

## 3. Testing the Client with a Mock Web Service Server

The Spring WS test support contains a [`MockWebServiceServer`](https://docs.spring.io/spring-ws/docs/current/reference/html/#_client_side_testing). It replaces the HTTP connection of a `WebServiceTemplate`: the template marshals the request into a real SOAP message, but sends it to the mock server, which checks it against our expectations and answers with the response we specify.

The `@WebServiceClientTest` annotation of Spring Boot [sets this up](https://docs.spring.io/spring-boot/reference/testing/spring-boot-applications.html#testing.spring-boot-applications.autoconfigured-webservices.client). It only creates the beans needed to test the `CreateOrderClient`, together with a `MockWebServiceServer` that is connected to every `WebServiceTemplate` created with the `WebServiceTemplateBuilder`. As our template is created in the `ClientConfig`, we add that class with `@Import`.

The mock server expects a request to the address of the service (`connectionTo()`), with exactly the expected XML payload (`payload()`). It answers with an order confirmation with identifier `5678`. At the end, `verify()` checks that all expected requests were received.

```java
package com.codenotfound.ws.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.ws.test.client.RequestMatchers.connectionTo;
import static org.springframework.ws.test.client.RequestMatchers.payload;
import static org.springframework.ws.test.client.ResponseCreators.withPayload;

import javax.xml.transform.Source;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webservices.test.autoconfigure.client.WebServiceClientTest;
import org.springframework.context.annotation.Import;
import org.springframework.ws.test.client.MockWebServiceServer;
import org.springframework.xml.transform.StringSource;

import com.codenotfound.ws.Orders;

@WebServiceClientTest(CreateOrderClient.class)
@Import(ClientConfig.class)
class CreateOrderClientMockServerTest {

  @Autowired
  private CreateOrderClient createOrderClient;

  @Autowired
  private MockWebServiceServer mockWebServiceServer;

  @Test
  void testCreateOrder() {
    Source requestPayload = new StringSource(
        "<ns2:order xmlns:ns2=\"http://codenotfound.com/types/order\">"
            + "<ns2:customer>"
            + "<ns2:firstName>Jane</ns2:firstName>"
            + "<ns2:lastName>Doe</ns2:lastName>"
            + "</ns2:customer>"
            + "<ns2:lineItems>"
            + "<ns2:lineItem>"
            + "<ns2:product>"
            + "<ns2:id>2</ns2:id>"
            + "<ns2:name>superman action figure</ns2:name>"
            + "</ns2:product>"
            + "<ns2:quantity>1</ns2:quantity>"
            + "</ns2:lineItem>"
            + "</ns2:lineItems>"
            + "</ns2:order>");
    Source responsePayload = new StringSource(
        "<ns2:orderConfirmation xmlns:ns2=\"http://codenotfound.com/types/order\">"
            + "<ns2:confirmationId>5678</ns2:confirmationId>"
            + "</ns2:orderConfirmation>");

    mockWebServiceServer.expect(connectionTo("http://localhost:8080/codenotfound/ws/order"))
        .andExpect(payload(requestPayload)).andRespond(withPayload(responsePayload));

    assertThat(createOrderClient.createOrder(Orders.customer(), Orders.lineItems()))
        .isEqualTo("5678");

    mockWebServiceServer.verify();
  }
}
```

> [!TIP]
> The `payload()` matcher compares the XML, not the text: the namespace prefixes, for example, do not matter.

## 4. Testing the Endpoint with a Mock Web Service Client

On the server side, the Spring WS test support has a [`MockWebServiceClient`](https://docs.spring.io/spring-ws/docs/current/reference/html/#_server_side_testing). It sends real SOAP messages to the Spring WS message dispatcher, which unmarshals them, finds the endpoint method, and marshals the response, all without a web server.

The `@WebServiceServerTest` annotation of Spring Boot only creates the beans needed to test the `CreateOrderEndpoint`, together with the `MockWebServiceClient`. We send an order with the `withPayload()` [request creator](https://docs.spring.io/spring-ws/docs/current/reference/html/#server-test-request-creator), and check the response with two [response matchers](https://docs.spring.io/spring-ws/docs/current/reference/html/#server-test-response-matcher): `noFault()` checks that the response is not a SOAP fault, and `xpath()` checks that it contains a confirmation identifier. As the identifier is random, we cannot compare the complete payload.

```java
package com.codenotfound.ws.endpoint;

import static org.springframework.ws.test.server.RequestCreators.withPayload;
import static org.springframework.ws.test.server.ResponseMatchers.noFault;
import static org.springframework.ws.test.server.ResponseMatchers.xpath;

import java.util.Map;

import javax.xml.transform.Source;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webservices.test.autoconfigure.server.WebServiceServerTest;
import org.springframework.ws.test.server.MockWebServiceClient;
import org.springframework.xml.transform.StringSource;

@WebServiceServerTest(CreateOrderEndpoint.class)
class CreateOrderEndpointMockClientTest {

  private static final Map<String, String> NAMESPACES =
      Map.of("ns2", "http://codenotfound.com/types/order");

  @Autowired
  private MockWebServiceClient mockWebServiceClient;

  @Test
  void testCreateOrder() {
    Source requestPayload = new StringSource(
        "<ns2:order xmlns:ns2=\"http://codenotfound.com/types/order\">"
            + "<ns2:customer>"
            + "<ns2:firstName>John</ns2:firstName>"
            + "<ns2:lastName>Doe</ns2:lastName>"
            + "</ns2:customer>"
            + "<ns2:lineItems>"
            + "<ns2:lineItem>"
            + "<ns2:product>"
            + "<ns2:id>1</ns2:id>"
            + "<ns2:name>batman action figure</ns2:name>"
            + "</ns2:product>"
            + "<ns2:quantity>1</ns2:quantity>"
            + "</ns2:lineItem>"
            + "</ns2:lineItems>"
            + "</ns2:order>");

    // the confirmation id is random, so we only check that it is there
    mockWebServiceClient.sendRequest(withPayload(requestPayload)).andExpect(noFault())
        .andExpect(xpath("/ns2:orderConfirmation/ns2:confirmationId", NAMESPACES).exists());
  }
}
```

> [!NOTE]
> The Spring WS reference documentation calls the tests with the mock server and the mock client _integration tests_, because they include the XML handling of Spring WS. We call the next test the integration test, as it is the only one that uses a real web server.

## 5. Integration Testing Client and Endpoint

The last test starts the complete application, with the embedded Tomcat server on a free port, exactly like in the [Hello World example](../spring-ws-hello-world/README.md#testing-the-web-service). The real client calls the real endpoint over HTTP. The test checks that the confirmation identifier looks like a UUID.

```java
package com.codenotfound.ws;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.util.TestSocketUtils;

import com.codenotfound.ws.client.CreateOrderClient;

@SpringBootTest(webEnvironment = WebEnvironment.DEFINED_PORT)
class CreateOrderIntegrationTest {

  // a free port instead of 8080, so the test also runs when something else uses port 8080
  private static final int PORT = TestSocketUtils.findAvailableTcpPort();

  @DynamicPropertySource
  static void serverPort(DynamicPropertyRegistry registry) {
    registry.add("server.port", () -> PORT);
  }

  @Autowired
  private CreateOrderClient createOrderClient;

  @Test
  void testCreateOrder() {
    // the real client calls the real endpoint, over HTTP
    assertThat(createOrderClient.createOrder(Orders.customer(), Orders.lineItems()))
        .matches("[0-9a-f-]{36}");
  }
}
```

> [!TIP]
> This test is a regular test that Maven runs in the `test` phase, like the others. If your integration tests take long, you can name them `*IT` and run them in the `integration-test` phase with the [Maven Failsafe Plugin](https://maven.apache.org/surefire/maven-failsafe-plugin/).

## Running the Tests

Open a command prompt in the project root folder and execute the following command (on Windows, use `mvnw` instead of `./mvnw`):

```bash
./mvnw test
```

All five tests pass. Note the differences in the log: only the integration test has the endpoint logging on a Tomcat thread (`io-16326-exec-1`), the others run everything on the `main` thread:

```text
[INFO] Running com.codenotfound.ws.client.CreateOrderClientMockServerTest
2026-12-15T06:22:20.078+01:00  INFO 16828 --- [           main] c.c.ws.client.CreateOrderClient          : Client sending order for customer[firstName=Jane,lastName=Doe]
2026-12-15T06:22:20.191+01:00  INFO 16828 --- [           main] c.c.ws.client.CreateOrderClient          : Client received confirmationId='5678'
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 2.326 s -- in com.codenotfound.ws.client.CreateOrderClientMockServerTest
[INFO] Running com.codenotfound.ws.client.CreateOrderClientTest
2026-12-15T06:22:20.472+01:00  INFO 16828 --- [           main] c.c.ws.client.CreateOrderClient          : Client sending order for customer[firstName=Jane,lastName=Doe]
2026-12-15T06:22:20.476+01:00  INFO 16828 --- [           main] c.c.ws.client.CreateOrderClient          : Client received confirmationId='1234'
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.235 s -- in com.codenotfound.ws.client.CreateOrderClientTest
[INFO] Running com.codenotfound.ws.CreateOrderIntegrationTest
2026-12-15T06:22:21.489+01:00  INFO 16828 --- [           main] c.c.ws.client.CreateOrderClient          : Client sending order for customer[firstName=Jane,lastName=Doe]
2026-12-15T06:22:21.636+01:00  INFO 16828 --- [io-16326-exec-1] c.c.ws.endpoint.CreateOrderEndpoint      : Endpoint received order for customer[firstName=Jane,lastName=Doe]
2026-12-15T06:22:21.637+01:00  INFO 16828 --- [io-16326-exec-1] c.c.ws.endpoint.CreateOrderEndpoint      : Endpoint sending confirmationId='3f7eac3d-b9b1-475b-9a99-5275a1194c27'
2026-12-15T06:22:21.659+01:00  INFO 16828 --- [           main] c.c.ws.client.CreateOrderClient          : Client received confirmationId='3f7eac3d-b9b1-475b-9a99-5275a1194c27'
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 1.170 s -- in com.codenotfound.ws.CreateOrderIntegrationTest
[INFO] Running com.codenotfound.ws.endpoint.CreateOrderEndpointMockClientTest
2026-12-15T06:22:21.774+01:00  INFO 16828 --- [           main] c.c.ws.endpoint.CreateOrderEndpoint      : Endpoint received order for customer[firstName=John,lastName=Doe]
2026-12-15T06:22:21.775+01:00  INFO 16828 --- [           main] c.c.ws.endpoint.CreateOrderEndpoint      : Endpoint sending confirmationId='1e4369ae-5540-4565-b8a1-aaed3de326b2'
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.129 s -- in com.codenotfound.ws.endpoint.CreateOrderEndpointMockClientTest
[INFO] Running com.codenotfound.ws.endpoint.CreateOrderEndpointTest
2026-12-15T06:22:21.795+01:00  INFO 16828 --- [           main] c.c.ws.endpoint.CreateOrderEndpoint      : Endpoint received order for customer[firstName=Jane,lastName=Doe]
2026-12-15T06:22:21.796+01:00  INFO 16828 --- [           main] c.c.ws.endpoint.CreateOrderEndpoint      : Endpoint sending confirmationId='f434b4f3-4b2c-4d92-8db7-38279de828f6'
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.003 s -- in com.codenotfound.ws.endpoint.CreateOrderEndpointTest
[INFO]
[INFO] Results:
[INFO]
[INFO] Tests run: 5, Failures: 0, Errors: 0, Skipped: 0
[INFO]
[INFO] BUILD SUCCESS
```

In this tutorial you learned five ways to test a Spring WS client and endpoint: plain unit tests, Mockito, the Spring WS mock server and mock client with the Spring Boot test slices, and an end-to-end integration test.

Next: learn how to log the HTTP headers of the requests and responses on the client and the server, in the [Spring WS Log HTTP Headers Example](../spring-ws-log-http-headers/README.md).

If you found this sample useful or have a question you would like to ask, [open an issue or start a discussion on GitHub](https://github.com/code-not-found/spring-ws/issues).
