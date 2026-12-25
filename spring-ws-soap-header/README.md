# Spring WS SOAP Header Example

_This tutorial is also on [codenotfound.com](https://codenotfound.com/blog/spring-ws-soap-header/)._

In this tutorial, you're going to learn how to add your own information to the header of a SOAP message on a [Spring Web Services](https://spring.io/projects/spring-ws) client, and how to read it in the endpoint with the `@SoapHeader` annotation. We use [Spring Boot](https://spring.io/projects/spring-boot) and [Maven](https://maven.apache.org/), and test both sides with the Spring WS test support.

Let's get started.

> [!TIP]
> If you want to learn more about Spring WS, head over to the [Spring WS tutorials page](../README.md).

## What is a SOAP Header?

A SOAP message is an XML document with an `Envelope` root element. The envelope contains an optional `Header` and a mandatory `Body`. The body holds the actual message, like our `listFlightsRequest`. The [header](https://www.w3.org/TR/2000/NOTE-SOAP-20000508/#_Toc478383497) is for extra information that is not part of the message itself, like authentication or transaction details.

<!-- readme-check: skip -->
```xml
<SOAP-ENV:Envelope xmlns:SOAP-ENV="http://schemas.xmlsoap.org/soap/envelope/">
  <SOAP-ENV:Header>
    <ns2:listFlightsSoapHeaders xmlns:ns2="http://example.org/TicketAgent.xsd">
      <clientId>abc123</clientId>
    </ns2:listFlightsSoapHeaders>
  </SOAP-ENV:Header>
  <SOAP-ENV:Body>
    <ns2:listFlightsRequest xmlns:ns2="http://example.org/TicketAgent.xsd"/>
  </SOAP-ENV:Body>
</SOAP-ENV:Envelope>
```

In this example, the client identifies itself with a `clientId` in a `listFlightsSoapHeaders` header element, as shown above. The endpoint reads it, and gives our gold client `abc123` an extra flight.

```mermaid
flowchart TD
    A[TicketAgentClient] -->|listFlightsRequest| B[WebServiceTemplate with callback]
    B -->|SOAP header with clientId, SOAP body with request| C[MessageDispatcherServlet]
    C -->|request and @SoapHeader element| D[TicketAgentEndpoint]
```

## General Project Overview

Tools used:

* Spring WS 5.1 (managed by Spring Boot)
* Spring Boot 4.2
* Java 25
* Maven 3.10 (provided by the Maven wrapper)

The setup of the project is based on the [Spring WS Hello World Example](../spring-ws-hello-world/README.md), so check that tutorial for an explanation of the `pom.xml`, the code generation and the Spring Boot configuration. Like the [Spring WS SOAPAction Header Example](../spring-ws-soapaction-header/README.md), it uses the `ticketagent.wsdl` from the [W3C WSDL 1.1 specification](https://www.w3.org/TR/wsdl11elementidentifiers/#Iri-ref-ex).

```text
spring-ws-soap-header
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
                │   └── TicketAgentClientTest.java
                └── endpoint
                    └── TicketAgentEndpointTest.java
```

## Defining the SOAP Header in the WSDL

We add the header to the contract in three steps. First, we define the `listFlightsSoapHeaders` element in the schema of the WSDL, with a `clientId`:

```xml
      <xs:element name="listFlightsSoapHeaders" type="xsTicketAgent:ListFlightsSoapHeaders" />
      <xs:complexType name="ListFlightsSoapHeaders">
        <xs:sequence>
          <xs:element name="clientId" type="xs:string" />
        </xs:sequence>
      </xs:complexType>
```

Next, we define a message with this element as its part:

```xml
  <wsdl:message name="listFlightsSoapHeaders">
    <wsdl:part name="header" element="xsTicketAgent:listFlightsSoapHeaders" />
  </wsdl:message>
```

Finally, the `soap:header` element in the binding of the `listFlights` operation says that this message goes in the SOAP header of the request:

```xml
    <wsdl:operation name="listFlights">
      <wsdl:input>
        <soap:header use="literal" part="header"
          message="tns:listFlightsSoapHeaders"></soap:header>
        <soap:body parts="body" use="literal" />
      </wsdl:input>
```

The JAXB Maven plugin generates a `ListFlightsSoapHeaders` class for the new element, next to the other `org.example.ticketagent` classes. Like the request and the response, the element refers to a named type, so we wrap the class in a `JAXBElement` with the `ObjectFactory`.

## Adding the SOAP Header on the Client

The client sends the `clientId` from our own `app.ticketagent.client-id` property, which we add to the `application.yml`:

```yaml
app:
  ticketagent:
    # address of the Ticket Agent web service, used by the client
    uri: http://localhost:${server.port}/codenotfound/ws/ticketagent
    # identifies the client, sent in the SOAP header of every request
    client-id: abc123
```

To add something to a request, we pass a `WebServiceMessageCallback` to `marshalSendAndReceive()`, as we did with the `SoapActionCallback` in the [SOAPAction tutorial](../spring-ws-soapaction-header/README.md). This time we write the callback ourselves, as a lambda. It gets the `SoapHeader` of the message, and uses the marshaller of the `WebServiceTemplate` (the `Jaxb2Marshaller` from the `ClientConfig`) to write the header element into it.

```java
package com.codenotfound.ws.client;

import java.math.BigInteger;
import java.util.List;

import org.example.ticketagent.ListFlightsSoapHeaders;
import org.example.ticketagent.ObjectFactory;
import org.example.ticketagent.TFlightsResponse;
import org.example.ticketagent.TListFlights;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.ws.client.core.WebServiceTemplate;
import org.springframework.ws.soap.SoapMessage;

import jakarta.xml.bind.JAXBElement;

@Component
public class TicketAgentClient {

  private static final Logger LOGGER = LoggerFactory.getLogger(TicketAgentClient.class);

  private final WebServiceTemplate webServiceTemplate;

  private final String clientId;

  public TicketAgentClient(WebServiceTemplate webServiceTemplate,
      @Value("${app.ticketagent.client-id}") String clientId) {
    this.webServiceTemplate = webServiceTemplate;
    this.clientId = clientId;
  }

  @SuppressWarnings("unchecked")
  public List<BigInteger> listFlights() {
    ObjectFactory factory = new ObjectFactory();
    JAXBElement<TListFlights> request =
        factory.createListFlightsRequest(factory.createTListFlights());

    // the SOAP header element, defined in the WSDL
    ListFlightsSoapHeaders listFlightsSoapHeaders = factory.createListFlightsSoapHeaders();
    listFlightsSoapHeaders.setClientId(clientId);
    JAXBElement<ListFlightsSoapHeaders> header =
        factory.createListFlightsSoapHeaders(listFlightsSoapHeaders);

    LOGGER.info("Client sending listFlightsRequest with clientId={}", clientId);

    JAXBElement<TFlightsResponse> response =
        (JAXBElement<TFlightsResponse>) webServiceTemplate.marshalSendAndReceive(request,
            // marshal the header element into the SOAP header, before the request is sent
            message -> webServiceTemplate.getMarshaller().marshal(header,
                ((SoapMessage) message).getSoapHeader().getResult()));

    LOGGER.info("Client received flights={}", response.getValue().getFlightNumber());
    return response.getValue().getFlightNumber();
  }
}
```

## Reading the SOAP Header in the Endpoint

On the endpoint side, the `@SoapHeader` annotation gives a method parameter the header element with the given qualified name, in the `{namespace}localName` notation. The parameter is a `SoapHeaderElement`, from which we read the XML with `getSource()`.

To turn the XML into a `ListFlightsSoapHeaders` object, we use the `JAXB.unmarshal()` convenience method. It needs only one line, but it is not the fastest way: its documentation says that performance critical code should use a `JAXBContext` (or a Spring `Jaxb2Marshaller`) directly.

The endpoint always returns flight 101, and adds flight 202 for our gold client `abc123`.

```java
package com.codenotfound.ws.endpoint;

import java.math.BigInteger;

import org.example.ticketagent.ListFlightsSoapHeaders;
import org.example.ticketagent.ObjectFactory;
import org.example.ticketagent.TFlightsResponse;
import org.example.ticketagent.TListFlights;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ws.server.endpoint.annotation.Endpoint;
import org.springframework.ws.server.endpoint.annotation.PayloadRoot;
import org.springframework.ws.server.endpoint.annotation.RequestPayload;
import org.springframework.ws.server.endpoint.annotation.ResponsePayload;
import org.springframework.ws.soap.SoapHeaderElement;
import org.springframework.ws.soap.server.endpoint.annotation.SoapHeader;

import jakarta.xml.bind.JAXB;
import jakarta.xml.bind.JAXBElement;

@Endpoint
public class TicketAgentEndpoint {

  private static final String NAMESPACE_URI = "http://example.org/TicketAgent.xsd";

  private static final String GOLD_CLIENT_ID = "abc123";

  private static final Logger LOGGER = LoggerFactory.getLogger(TicketAgentEndpoint.class);

  @PayloadRoot(namespace = NAMESPACE_URI, localPart = "listFlightsRequest")
  @ResponsePayload
  public JAXBElement<TFlightsResponse> listFlights(
      @RequestPayload JAXBElement<TListFlights> request,
      @SoapHeader("{" + NAMESPACE_URI + "}listFlightsSoapHeaders") SoapHeaderElement header) {
    ObjectFactory factory = new ObjectFactory();
    TFlightsResponse tFlightsResponse = factory.createTFlightsResponse();
    tFlightsResponse.getFlightNumber().add(BigInteger.valueOf(101));

    // the header element is null when the SOAP header of the request does not contain it
    if (header != null) {
      String clientId =
          JAXB.unmarshal(header.getSource(), ListFlightsSoapHeaders.class).getClientId();
      LOGGER.info("Endpoint received clientId={}", clientId);

      // our gold client gets an extra flight
      if (GOLD_CLIENT_ID.equals(clientId)) {
        tFlightsResponse.getFlightNumber().add(BigInteger.valueOf(202));
      }
    } else {
      LOGGER.info("Endpoint received no listFlightsSoapHeaders");
    }

    return factory.createListFlightsResponse(tFlightsResponse);
  }
}
```

> [!IMPORTANT]
> When the SOAP header does not contain the `listFlightsSoapHeaders` element, the `header` parameter is `null`. But when the request has no SOAP `Header` element at all, Spring WS cannot resolve the parameter, and answers with a SOAP fault: `SOAP header is null`. As the WSDL makes the header part of the request, a client should always send it.

## Testing the SOAP Header

Like in the [SOAPAction tutorial](../spring-ws-soapaction-header/README.md#testing-the-soapaction-header), we test the client and the endpoint each on their own with the Spring Boot test slices and the Spring WS test support, and then together over HTTP.

For the client, the `MockWebServiceServer` checks two expectations, with request matchers that come with Spring WS:

* `soapHeader()` checks that the SOAP header contains an element with the given qualified name.
* `soapEnvelope()` compares the complete SOAP envelope, header and body, with the expected XML. This also checks the value of the `clientId`.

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
    Source requestEnvelope = new StringSource(
        "<SOAP-ENV:Envelope xmlns:SOAP-ENV=\"http://schemas.xmlsoap.org/soap/envelope/\">"
            + "<SOAP-ENV:Header>"
            + "<ns2:listFlightsSoapHeaders xmlns:ns2=\"http://example.org/TicketAgent.xsd\">"
            + "<clientId>abc123</clientId>"
            + "</ns2:listFlightsSoapHeaders>"
            + "</SOAP-ENV:Header>"
            + "<SOAP-ENV:Body>"
            + "<ns2:listFlightsRequest xmlns:ns2=\"http://example.org/TicketAgent.xsd\"/>"
            + "</SOAP-ENV:Body>"
            + "</SOAP-ENV:Envelope>");
    Source responsePayload = new StringSource(
        "<ns2:listFlightsResponse xmlns:ns2=\"http://example.org/TicketAgent.xsd\">"
            + "<flightNumber>101</flightNumber>"
            + "</ns2:listFlightsResponse>");

    // check that the header is present, and that the complete envelope is as expected
    mockWebServiceServer
        .expect(soapHeader(new QName("http://example.org/TicketAgent.xsd", "listFlightsSoapHeaders")))
        .andExpect(soapEnvelope(requestEnvelope)).andRespond(withPayload(responsePayload));

    assertThat(ticketAgentClient.listFlights()).containsExactly(BigInteger.valueOf(101));

    mockWebServiceServer.verify();
  }
}
```

When the `clientId` is different, the test fails with a clear message, for example `Envelopes are different, Expected text value 'abc123' but was 'xyz'`.

For the endpoint, the `withSoapEnvelope()` request creator lets the `MockWebServiceClient` send a complete SOAP envelope, including the header. The test contains three test cases, one for each situation of the header:

* `testListFlightsWithGoldClientId()` sends the header with `clientId` `abc123`, and expects flights 101 and 202.
* `testListFlightsWithoutHeaderElement()` sends an empty SOAP header, and expects only flight 101.
* `testListFlightsWithoutSoapHeader()` sends a request without SOAP header, and expects the `SOAP header is null` fault.

```java
  @Test
  void testListFlightsWithoutSoapHeader() {
    // no SOAP header at all: Spring WS cannot resolve the @SoapHeader parameter
    Source requestEnvelope = new StringSource(
        "<SOAP-ENV:Envelope xmlns:SOAP-ENV=\"http://schemas.xmlsoap.org/soap/envelope/\">"
            + "<SOAP-ENV:Body>"
            + "<ns2:listFlightsRequest xmlns:ns2=\"http://example.org/TicketAgent.xsd\"/>"
            + "</SOAP-ENV:Body>"
            + "</SOAP-ENV:Envelope>");

    mockWebServiceClient.sendRequest(withSoapEnvelope(requestEnvelope))
        .andExpect(serverOrReceiverFault("SOAP header is null"));
  }
```

Finally, the `SpringWsApplicationTest` lets the client call the endpoint over HTTP. As the client sends our gold `clientId`, it gets both flights:

```java
  @Test
  void testListFlights() {
    // the client sends the gold client id abc123, so we get the extra flight
    assertThat(ticketAgentClient.listFlights()).containsExactly(BigInteger.valueOf(101),
        BigInteger.valueOf(202));
  }
```

Open a command prompt in the project root folder and execute the following command (on Windows, use `mvnw` instead of `./mvnw`):

```bash
./mvnw test
```

The result is a successful build:

```text
2026-12-14T23:08:13.597+01:00  INFO 17904 --- [           main] c.c.ws.client.TicketAgentClient          : Client sending listFlightsRequest with clientId=abc123
2026-12-14T23:08:13.797+01:00  INFO 17904 --- [io-16944-exec-1] c.c.ws.endpoint.TicketAgentEndpoint      : Endpoint received clientId=abc123
2026-12-14T23:08:13.821+01:00  INFO 17904 --- [           main] c.c.ws.client.TicketAgentClient          : Client received flights=[101, 202]
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 2.715 s -- in com.codenotfound.SpringWsApplicationTest
[INFO] Running com.codenotfound.ws.client.TicketAgentClientTest
2026-12-14T23:08:13.995+01:00  INFO 17904 --- [           main] c.c.ws.client.TicketAgentClient          : Client sending listFlightsRequest with clientId=abc123
2026-12-14T23:08:14.029+01:00  INFO 17904 --- [           main] c.c.ws.client.TicketAgentClient          : Client received flights=[101]
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.152 s -- in com.codenotfound.ws.client.TicketAgentClientTest
[INFO] Running com.codenotfound.ws.endpoint.TicketAgentEndpointTest
2026-12-14T23:08:14.146+01:00  INFO 17904 --- [           main] c.c.ws.endpoint.TicketAgentEndpoint      : Endpoint received clientId=abc123
2026-12-14T23:08:14.161+01:00  INFO 17904 --- [           main] c.c.ws.endpoint.TicketAgentEndpoint      : Endpoint received no listFlightsSoapHeaders
[INFO] Tests run: 3, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.143 s -- in com.codenotfound.ws.endpoint.TicketAgentEndpointTest
[INFO]
[INFO] Results:
[INFO]
[INFO] Tests run: 5, Failures: 0, Errors: 0, Skipped: 0
[INFO]
[INFO] BUILD SUCCESS
```

## Trying It Out

Start the application with `./mvnw spring-boot:run`, and send a request with the header with `curl`:

```bash
curl -H "Content-Type: text/xml" -d '<soapenv:Envelope xmlns:soapenv="http://schemas.xmlsoap.org/soap/envelope/" xmlns:tic="http://example.org/TicketAgent.xsd"><soapenv:Header><tic:listFlightsSoapHeaders><clientId>abc123</clientId></tic:listFlightsSoapHeaders></soapenv:Header><soapenv:Body><tic:listFlightsRequest/></soapenv:Body></soapenv:Envelope>' http://localhost:8080/codenotfound/ws/ticketagent
```

The endpoint recognizes our gold client, and answers with two flights:

```text
<SOAP-ENV:Envelope xmlns:SOAP-ENV="http://schemas.xmlsoap.org/soap/envelope/"><SOAP-ENV:Header/><SOAP-ENV:Body><ns3:listFlightsResponse xmlns:ns3="http://example.org/TicketAgent.xsd"><flightNumber>101</flightNumber><flightNumber>202</flightNumber></ns3:listFlightsResponse></SOAP-ENV:Body></SOAP-ENV:Envelope>
```

Remove the complete `soapenv:Header` element from the request, and you get the fault:

```text
<SOAP-ENV:Envelope xmlns:SOAP-ENV="http://schemas.xmlsoap.org/soap/envelope/"><SOAP-ENV:Header/><SOAP-ENV:Body><SOAP-ENV:Fault><faultcode>SOAP-ENV:Server</faultcode><faultstring xml:lang="en">SOAP header is null</faultstring></SOAP-ENV:Fault></SOAP-ENV:Body></SOAP-ENV:Envelope>
```

In this tutorial you learned how to define a SOAP header in a WSDL, how to add it to a request on a Spring WS client, how to read it in the endpoint with `@SoapHeader`, and how to test both.

Next: learn how to unit test a Spring WS client and endpoint, and how to test them end to end, in the [Spring WS Unit Test Example](../spring-ws-unit-test/README.md).

If you found this sample useful or have a question you would like to ask, [open an issue or start a discussion on GitHub](https://github.com/code-not-found/spring-ws/issues).
