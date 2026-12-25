# Spring WS SOAPAction Header Example

_This tutorial is also on [codenotfound.com](https://codenotfound.com/blog/spring-ws-soapaction-header/)._

In this tutorial, you're going to learn how to set the SOAPAction header on a [Spring Web Services](https://spring.io/projects/spring-ws) client, and how to use it in the endpoint to decide which method handles a request. We use [Spring Boot](https://spring.io/projects/spring-boot) and [Maven](https://maven.apache.org/), and test both sides with the Spring WS test support.

Let's get started.

> [!TIP]
> If you want to learn more about Spring WS, head over to the [Spring WS tutorials page](../README.md).

## What is the SOAPAction Header?

According to the SOAP 1.1 specification, the [SOAPAction HTTP header field](https://www.w3.org/TR/2000/NOTE-SOAP-20000508/#_Toc478383528) can be used to indicate the intent of a SOAP request. There are no restrictions on its format, and a client must send it with every SOAP request over HTTP. Its value is usually a URI that identifies the operation, as defined in the WSDL.

A server can use the SOAPAction to route a request, without having to look at the XML message. In this example, the client sets the SOAPAction and the endpoint uses it to select the method that handles the request:

```mermaid
flowchart TD
    A[TicketAgentClient] -->|listFlightsRequest| B[WebServiceTemplate with SoapActionCallback]
    B -->|HTTP POST with SOAPAction header| C[MessageDispatcherServlet]
    C -->|SOAPAction matches @SoapAction| D[TicketAgentEndpoint.listFlights]
```

## General Project Overview

Tools used:

* Spring WS 5.1 (managed by Spring Boot)
* Spring Boot 4.2
* Java 25
* Maven 3.10 (provided by the Maven wrapper)

The setup of the project is based on the [Spring WS Hello World Example](../spring-ws-hello-world/README.md), so check that tutorial for an explanation of the `pom.xml`, the code generation and the Spring Boot configuration. The `spring-boot-starter-webservices-test` dependency in the `pom.xml` already contains the Spring WS test support that we use in this tutorial.

Instead of the Hello World WSDL, we use the `ticketagent.wsdl` from the [W3C WSDL 1.1 specification](https://www.w3.org/TR/wsdl11elementidentifiers/#Iri-ref-ex). It defines a `listFlights` operation, that returns the flight numbers for a trip. The original WSDL has no SOAPAction, so we added one in the binding, using the `soapAction` attribute of the `soap:operation` element:

```xml
  <wsdl:binding name="TicketAgentSoap" type="tns:TicketAgent">
    <soap:binding style="document"
      transport="http://schemas.xmlsoap.org/soap/http" />
    <wsdl:operation name="listFlights">
      <soap:operation soapAction="http://example.com/TicketAgent/listFlights" />
      <wsdl:input>
        <soap:body parts="body" use="literal" />
      </wsdl:input>
      <wsdl:output>
        <soap:body parts="body" use="literal" />
      </wsdl:output>
    </wsdl:operation>
  </wsdl:binding>
```

> [!NOTE]
> Spring WS does not read the SOAPAction from the WSDL. The WSDL tells the clients which value to send, but in the client and the endpoint you have to set it yourself, as shown below.

The project has the following directory structure:

```text
spring-ws-soapaction-header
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
    │   │       │   └── TicketAgentClient.java
    │   │       └── endpoint
    │   │           └── TicketAgentEndpoint.java
    │   └── resources
    │       ├── application.yml
    │       └── wsdl
    │           └── ticketagent.wsdl
    └── test
        └── java/com/codenotfound
            ├── SpringWsApplicationTest.java
            └── ws
                ├── client
                │   ├── SoapActionMatcher.java
                │   └── TicketAgentClientTest.java
                └── endpoint
                    ├── SoapActionCreator.java
                    └── TicketAgentEndpointTest.java
```

The `application.yml` is the same as in the Hello World example, except for the address of the service that the client calls:

```yaml
app:
  ticketagent:
    # address of the Ticket Agent web service, used by the client
    uri: http://localhost:${server.port}/codenotfound/ws/ticketagent
```

The JAXB Maven plugin generates the `TListFlights` and `TFlightsResponse` classes in the `org.example.ticketagent` package. In this WSDL, the `listFlightsRequest` and `listFlightsResponse` elements refer to a named type, instead of defining their own. As a result, the generated classes are not annotated with `@XmlRootElement`, and we wrap them in a `JAXBElement` that holds the element name. The generated `ObjectFactory` has a method that creates this wrapper for each element.

## Setting the SOAPAction on the Client

The `WebServiceTemplate` methods accept a `WebServiceMessageCallback`. This callback gets access to the request message after it is created, and before it is sent. Spring WS contains a `SoapActionCallback` that sets the SOAPAction: pass a new instance with the SOAPAction value to `marshalSendAndReceive()`.

> [!TIP]
> To set more than the SOAPAction, you can implement your own `WebServiceMessageCallback`. Cast the message to a `SoapMessage` and call its `setSoapAction()` method.

The `ClientConfig` is the same as in the Hello World example, except for the context path of the marshaller: `org.example.ticketagent`. The `TicketAgentClient`:

```java
package com.codenotfound.ws.client;

import java.math.BigInteger;
import java.util.List;

import org.example.ticketagent.ObjectFactory;
import org.example.ticketagent.TFlightsResponse;
import org.example.ticketagent.TListFlights;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.ws.client.core.WebServiceTemplate;
import org.springframework.ws.soap.client.core.SoapActionCallback;

import jakarta.xml.bind.JAXBElement;

@Component
public class TicketAgentClient {

  public static final String LIST_FLIGHTS_SOAP_ACTION =
      "http://example.com/TicketAgent/listFlights";

  private static final Logger LOGGER = LoggerFactory.getLogger(TicketAgentClient.class);

  private final WebServiceTemplate webServiceTemplate;

  public TicketAgentClient(WebServiceTemplate webServiceTemplate) {
    this.webServiceTemplate = webServiceTemplate;
  }

  @SuppressWarnings("unchecked")
  public List<BigInteger> listFlights() {
    ObjectFactory factory = new ObjectFactory();
    JAXBElement<TListFlights> request =
        factory.createListFlightsRequest(factory.createTListFlights());

    LOGGER.info("Client sending listFlightsRequest with SOAPAction={}", LIST_FLIGHTS_SOAP_ACTION);

    // the SoapActionCallback sets the SOAPAction before the request is sent
    JAXBElement<TFlightsResponse> response =
        (JAXBElement<TFlightsResponse>) webServiceTemplate.marshalSendAndReceive(request,
            new SoapActionCallback(LIST_FLIGHTS_SOAP_ACTION));

    LOGGER.info("Client received flights={}", response.getValue().getFlightNumber());
    return response.getValue().getFlightNumber();
  }
}
```

## Routing on the SOAPAction in the Endpoint

The [endpoint mapping](https://docs.spring.io/spring-ws/docs/current/reference/html/#server-endpoint-mapping) decides which endpoint method handles an incoming message. In the Hello World example we used `@PayloadRoot`, which looks at the root element of the message. Here we use `@SoapAction` instead: the `listFlights()` method is invoked for every message with the given SOAPAction.

To read the SOAPAction in the method itself, add a `MessageContext` parameter. Its `getRequest()` method returns the request message, which for SOAP is a `SoapMessage` with a `getSoapAction()` method.

```java
package com.codenotfound.ws.endpoint;

import java.math.BigInteger;

import org.example.ticketagent.ObjectFactory;
import org.example.ticketagent.TFlightsResponse;
import org.example.ticketagent.TListFlights;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ws.context.MessageContext;
import org.springframework.ws.server.endpoint.annotation.Endpoint;
import org.springframework.ws.server.endpoint.annotation.RequestPayload;
import org.springframework.ws.server.endpoint.annotation.ResponsePayload;
import org.springframework.ws.soap.SoapMessage;
import org.springframework.ws.soap.server.endpoint.annotation.SoapAction;

import jakarta.xml.bind.JAXBElement;

@Endpoint
public class TicketAgentEndpoint {

  public static final String LIST_FLIGHTS_SOAP_ACTION =
      "http://example.com/TicketAgent/listFlights";

  private static final Logger LOGGER = LoggerFactory.getLogger(TicketAgentEndpoint.class);

  // map a message to this method based on the SOAPAction
  @SoapAction(LIST_FLIGHTS_SOAP_ACTION)
  @ResponsePayload
  public JAXBElement<TFlightsResponse> listFlights(
      @RequestPayload JAXBElement<TListFlights> request, MessageContext messageContext) {
    // access the SOAPAction value
    SoapMessage soapMessage = (SoapMessage) messageContext.getRequest();
    LOGGER.info("Endpoint received SOAPAction={}", soapMessage.getSoapAction());

    ObjectFactory factory = new ObjectFactory();
    TFlightsResponse tFlightsResponse = factory.createTFlightsResponse();
    tFlightsResponse.getFlightNumber().add(BigInteger.valueOf(101));

    return factory.createListFlightsResponse(tFlightsResponse);
  }
}
```

> [!NOTE]
> The client and the endpoint each define the SOAPAction value, because in a real project they are separate applications. The value comes from the WSDL, which is the contract between them.

## Testing the SOAPAction Header

We test the client and the endpoint each on their own, with the Spring WS test support, and then together over HTTP.

### Testing the Client

`@WebServiceClientTest` is a Spring Boot test annotation that only creates the beans needed to test a web service client: here the `TicketAgentClient`. It also creates a `MockWebServiceServer`, and connects every `WebServiceTemplate` that is built with the `WebServiceTemplateBuilder` to it. As our template is created in the `ClientConfig`, we add that class with `@Import`.

The mock server checks the requests it receives against our expectations, and answers with the response we specify, without any network traffic. Spring WS has no ready-made check for the SOAPAction, so we write our own [`RequestMatcher`](https://docs.spring.io/spring-ws/docs/current/reference/html/#client-test-request-matcher). Spring WS sends the SOAPAction between double quotes. The `SoapUtils.escapeAction()` method adds these to our expected value.

```java
package com.codenotfound.ws.client;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;

import org.springframework.ws.WebServiceMessage;
import org.springframework.ws.soap.SoapMessage;
import org.springframework.ws.soap.support.SoapUtils;
import org.springframework.ws.test.client.RequestMatcher;

public class SoapActionMatcher implements RequestMatcher {

  private final String expectedSoapAction;

  public SoapActionMatcher(String expectedSoapAction) {
    // a SOAPAction is sent between double quotes
    this.expectedSoapAction = SoapUtils.escapeAction(expectedSoapAction);
  }

  @Override
  public void match(URI uri, WebServiceMessage request) {
    assertThat(request).isInstanceOf(SoapMessage.class);
    assertThat(((SoapMessage) request).getSoapAction()).isEqualTo(expectedSoapAction);
  }
}
```

In the test case, the mock server expects a request with the SOAPAction and the `listFlightsRequest` payload, and answers with a `listFlightsResponse` that contains flight 101. The `verify()` call at the end checks that all expected requests were received.

```java
@WebServiceClientTest(TicketAgentClient.class)
@Import(ClientConfig.class)
class TicketAgentClientTest {

  @Autowired
  private TicketAgentClient ticketAgentClient;

  @Autowired
  private MockWebServiceServer mockWebServiceServer;

  @Test
  void testListFlights() {
    Source requestPayload = new StringSource(
        "<ns2:listFlightsRequest xmlns:ns2=\"http://example.org/TicketAgent.xsd\"/>");
    Source responsePayload = new StringSource(
        "<ns2:listFlightsResponse xmlns:ns2=\"http://example.org/TicketAgent.xsd\">"
            + "<flightNumber>101</flightNumber>"
            + "</ns2:listFlightsResponse>");

    // check that the request contains the SOAPAction, using our own matcher
    mockWebServiceServer
        .expect(new SoapActionMatcher(TicketAgentClient.LIST_FLIGHTS_SOAP_ACTION))
        .andExpect(payload(requestPayload)).andRespond(withPayload(responsePayload));

    assertThat(ticketAgentClient.listFlights()).containsExactly(BigInteger.valueOf(101));

    mockWebServiceServer.verify();
  }
}
```

### Testing the Endpoint

For the endpoint, `@WebServiceServerTest` only creates the beans needed to test the `TicketAgentEndpoint`, together with a `MockWebServiceClient`. This mock client sends requests directly to the Spring WS message dispatcher, without a web server.

The ready-made [request creators](https://docs.spring.io/spring-ws/docs/current/reference/html/#server-test-request-creator) of Spring WS create a request without a SOAPAction. Our own `SoapActionCreator` uses one of them to create the request from a payload, and then sets the SOAPAction on it.

```java
package com.codenotfound.ws.endpoint;

import java.io.IOException;

import javax.xml.transform.Source;

import org.springframework.ws.WebServiceMessage;
import org.springframework.ws.WebServiceMessageFactory;
import org.springframework.ws.soap.SoapMessage;
import org.springframework.ws.test.server.RequestCreator;
import org.springframework.ws.test.server.RequestCreators;

public class SoapActionCreator implements RequestCreator {

  private final RequestCreator payloadCreator;

  private final String soapAction;

  public SoapActionCreator(Source payload, String soapAction) {
    this.payloadCreator = RequestCreators.withPayload(payload);
    this.soapAction = soapAction;
  }

  @Override
  public WebServiceMessage createRequest(WebServiceMessageFactory messageFactory)
      throws IOException {
    SoapMessage request = (SoapMessage) payloadCreator.createRequest(messageFactory);
    request.setSoapAction(soapAction);
    return request;
  }
}
```

The endpoint test contains two test cases:

* `testListFlights()` sends a request with the SOAPAction, and checks the response payload.
* `testListFlightsWithoutSoapAction()` sends the same payload without a SOAPAction. As the endpoint method is selected on the SOAPAction only, no endpoint is found, and the mock client fails with an `AssertionError`.

The mock client logs the error with a stack trace, before it throws it. As the second test expects this error, we turn off the logging of the mock client for this test class.

```java
// the mock client logs a stack trace when no endpoint is found: the second test expects that
@WebServiceServerTest(value = TicketAgentEndpoint.class,
    properties = "logging.level.org.springframework.ws.test.server.MockWebServiceClient=OFF")
class TicketAgentEndpointTest {

  private static final Source REQUEST_PAYLOAD = new StringSource(
      "<ns2:listFlightsRequest xmlns:ns2=\"http://example.org/TicketAgent.xsd\"/>");

  @Autowired
  private MockWebServiceClient mockWebServiceClient;

  @Test
  void testListFlights() {
    Source responsePayload = new StringSource(
        "<ns2:listFlightsResponse xmlns:ns2=\"http://example.org/TicketAgent.xsd\">"
            + "<flightNumber>101</flightNumber>"
            + "</ns2:listFlightsResponse>");

    mockWebServiceClient
        .sendRequest(
            new SoapActionCreator(REQUEST_PAYLOAD, TicketAgentEndpoint.LIST_FLIGHTS_SOAP_ACTION))
        .andExpect(payload(responsePayload));
  }

  @Test
  void testListFlightsWithoutSoapAction() {
    // without the SOAPAction, the same payload does not match any endpoint method
    assertThatThrownBy(() -> mockWebServiceClient.sendRequest(withPayload(REQUEST_PAYLOAD)))
        .isInstanceOf(AssertionError.class)
        .hasMessageStartingWith("No endpoint can be found for request");
  }
}
```

### Testing Client and Endpoint Together

Finally, the `SpringWsApplicationTest` starts the complete application on a free port, exactly like in the [Hello World example](../spring-ws-hello-world/README.md#testing-the-web-service). The client calls the endpoint over HTTP, which shows that the SOAPAction header really travels from one to the other.

```java
  @Test
  void testListFlights() {
    assertThat(ticketAgentClient.listFlights()).containsExactly(BigInteger.valueOf(101));
  }
```

### Running the Tests

Open a command prompt in the project root folder and execute the following command (on Windows, use `mvnw` instead of `./mvnw`):

```bash
./mvnw test
```

The result is a successful build. The endpoint logs the SOAPAction it receives, between double quotes. For the request without SOAPAction, Spring WS logs that no endpoint mapping was found:

```text
2026-12-14T23:00:05.798+01:00  INFO 19980 --- [           main] c.c.ws.client.TicketAgentClient          : Client sending listFlightsRequest with SOAPAction=http://example.com/TicketAgent/listFlights
2026-12-14T23:00:05.959+01:00  INFO 19980 --- [nio-9112-exec-1] c.c.ws.endpoint.TicketAgentEndpoint      : Endpoint received SOAPAction="http://example.com/TicketAgent/listFlights"
2026-12-14T23:00:05.980+01:00  INFO 19980 --- [           main] c.c.ws.client.TicketAgentClient          : Client received flights=[101]
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 2.290 s -- in com.codenotfound.SpringWsApplicationTest
[INFO] Running com.codenotfound.ws.client.TicketAgentClientTest
2026-12-14T23:00:06.126+01:00  INFO 19980 --- [           main] c.c.ws.client.TicketAgentClient          : Client sending listFlightsRequest with SOAPAction=http://example.com/TicketAgent/listFlights
2026-12-14T23:00:06.152+01:00  INFO 19980 --- [           main] c.c.ws.client.TicketAgentClient          : Client received flights=[101]
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.128 s -- in com.codenotfound.ws.client.TicketAgentClientTest
[INFO] Running com.codenotfound.ws.endpoint.TicketAgentEndpointTest
2026-12-14T23:00:06.233+01:00  INFO 19980 --- [           main] c.c.ws.endpoint.TicketAgentEndpoint      : Endpoint received SOAPAction="http://example.com/TicketAgent/listFlights"
2026-12-14T23:00:06.243+01:00  WARN 19980 --- [           main] o.s.ws.server.EndpointNotFound           : No endpoint mapping found for [SaajSoapMessage {http://example.org/TicketAgent.xsd}listFlightsRequest]
[INFO] Tests run: 2, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.087 s -- in com.codenotfound.ws.endpoint.TicketAgentEndpointTest
[INFO]
[INFO] Results:
[INFO]
[INFO] Tests run: 4, Failures: 0, Errors: 0, Skipped: 0
[INFO]
[INFO] BUILD SUCCESS
```

> [!TIP]
> The [Spring WS Unit Test Example](../spring-ws-unit-test/README.md) covers the Spring WS test support in more detail.

## Trying It Out

Start the application with `./mvnw spring-boot:run`, and send a request without SOAPAction header with `curl`:

```bash
curl -i -H "Content-Type: text/xml" -d '<soapenv:Envelope xmlns:soapenv="http://schemas.xmlsoap.org/soap/envelope/" xmlns:tic="http://example.org/TicketAgent.xsd"><soapenv:Body><tic:listFlightsRequest/></soapenv:Body></soapenv:Envelope>' http://localhost:8080/codenotfound/ws/ticketagent
```

No endpoint is found for this request, which results in an HTTP `404`:

```text
HTTP/1.1 404
Content-Length: 0
```

Add the SOAPAction header with `-H 'SOAPAction: "http://example.com/TicketAgent/listFlights"'`, and the endpoint answers with flight 101:

```text
<SOAP-ENV:Envelope xmlns:SOAP-ENV="http://schemas.xmlsoap.org/soap/envelope/"><SOAP-ENV:Header/><SOAP-ENV:Body><ns3:listFlightsResponse xmlns:ns3="http://example.org/TicketAgent.xsd"><flightNumber>101</flightNumber></ns3:listFlightsResponse></SOAP-ENV:Body></SOAP-ENV:Envelope>
```

In this tutorial you learned how to set the SOAPAction header on a Spring WS client, how to route requests on it with `@SoapAction`, and how to test both with the Spring WS test support.

Next: learn how to add your own information to the header of a SOAP message, in the [Spring WS SOAP Header Example](../spring-ws-soap-header/README.md).

If you found this sample useful or have a question you would like to ask, [open an issue or start a discussion on GitHub](https://github.com/code-not-found/spring-ws/issues).
