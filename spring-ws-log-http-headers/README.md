# Spring WS Log HTTP Headers Example

_This tutorial is also on [codenotfound.com](https://codenotfound.com/blog/spring-ws-log-http-headers/)._

In this tutorial, you're going to learn how to log the HTTP headers of the messages that a [Spring Web Services](https://spring.io/projects/spring-ws) client and endpoint send and receive. We use [Spring Boot](https://spring.io/projects/spring-boot) and [Maven](https://maven.apache.org/).

Let's get started.

> [!TIP]
> If you want to learn more about Spring WS, head over to the [Spring WS tutorials page](../README.md).

## Why Spring WS Does Not Log HTTP Headers

Spring WS is transport-agnostic: a SOAP message can travel over HTTP, but also over JMS or email. Because of this, Spring WS only ships with [logging at the SOAP message level](https://docs.spring.io/spring-ws/docs/current/reference/html/#logging), and not with logging of HTTP headers like for example [Apache CXF](https://cxf.apache.org/) does.

You can still log the HTTP headers with an interceptor. An interceptor adds processing before and after a message is handled, without changing the code that handles the message. We add one interceptor on the client and one on the endpoint:

```mermaid
flowchart TD
    A[TicketAgentClient] --> B[LogHttpHeaderClientInterceptor]
    B -->|HTTP request| C[LogHttpHeaderEndpointInterceptor]
    C --> D[TicketAgentEndpoint]
    D -->|response| C
    C -->|HTTP response| B
    B -->|response| A
```

## General Project Overview

Tools used:

* Spring WS 5.1 (managed by Spring Boot)
* Spring Boot 4.2
* Java 25
* Maven 3.10 (provided by the Maven wrapper)

The setup of the project is based on the [Spring WS Hello World Example](../spring-ws-hello-world/README.md), so check that tutorial for an explanation of the `pom.xml`, the code generation and the Spring Boot configuration. Instead of the Hello World WSDL, we use the `ticketagent.wsdl` from the [W3C WSDL 1.1 specification](https://www.w3.org/TR/wsdl11elementidentifiers/#Iri-ref-ex), like in the [Spring WS SOAPAction Header Example](../spring-ws-soapaction-header/README.md). The `TicketAgentClient` and `TicketAgentEndpoint` are the same as in that example, but without the SOAPAction.

The project has the following directory structure:

```text
spring-ws-log-http-headers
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
    │   │       ├── endpoint
    │   │       │   ├── TicketAgentEndpoint.java
    │   │       │   └── WebServiceConfig.java
    │   │       └── interceptor
    │   │           ├── ByteArrayTransportOutputStream.java
    │   │           ├── HttpLoggingUtils.java
    │   │           ├── LogHttpHeaderClientInterceptor.java
    │   │           └── LogHttpHeaderEndpointInterceptor.java
    │   └── resources
    │       ├── application.yml
    │       └── wsdl
    │           └── ticketagent.wsdl
    └── test
        └── java/com/codenotfound
            ├── SpringWsApplicationTest.java
            └── ws
                └── interceptor
                    └── HttpLoggingUtilsTest.java
```

## Getting the HTTP Headers

To get the HTTP headers of a message, we use the `writeTo()` method of the `WebServiceMessage` interface. It writes the message to an output stream. If that stream is a `TransportOutputStream`, it [writes the headers as well](https://docs.spring.io/spring-ws/docs/current/api/org/springframework/ws/WebServiceMessage.html#writeTo(java.io.OutputStream)).

Spring WS has no public `TransportOutputStream` that we can use, so we extend the abstract class. The `addHeader()` method writes each header as a `name: value` line, and `createOutputStream()` returns the stream to which the message content is written. Both end up in the same `ByteArrayOutputStream`, and `toString()` returns everything as text.

```java
package com.codenotfound.ws.interceptor;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

import org.springframework.ws.transport.TransportOutputStream;

/**
 * Collects the headers and the content that a {@code WebServiceMessage} writes to a transport.
 */
public class ByteArrayTransportOutputStream extends TransportOutputStream {

  private final ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();

  @Override
  public void addHeader(String name, String value) throws IOException {
    byteArrayOutputStream.write((name + ": " + value + "\n").getBytes(StandardCharsets.UTF_8));
  }

  @Override
  protected OutputStream createOutputStream() {
    return byteArrayOutputStream;
  }

  @Override
  public String toString() {
    return byteArrayOutputStream.toString(StandardCharsets.UTF_8);
  }
}
```

The `HttpLoggingUtils` class has a single `logMessage()` method that both interceptors call. It writes the message to a `ByteArrayTransportOutputStream` and logs the result. If writing the message fails, it logs an error instead: logging should never break the web service call.

```java
public final class HttpLoggingUtils {

  private static final Logger LOGGER = LoggerFactory.getLogger(HttpLoggingUtils.class);

  private HttpLoggingUtils() {}

  public static void logMessage(String id, WebServiceMessage webServiceMessage) {
    try {
      // writeTo() also writes the headers, because the stream is a TransportOutputStream
      ByteArrayTransportOutputStream outputStream = new ByteArrayTransportOutputStream();
      webServiceMessage.writeTo(outputStream);

      LOGGER.info("{}\n{}", id, outputStream);
    } catch (IOException e) {
      LOGGER.error("Unable to log HTTP message.", e);
    }
  }
}
```

## Logging the Client HTTP Headers

A client interceptor implements the `ClientInterceptor` interface. Spring WS contains a `ClientInterceptorAdapter` base class that implements all methods, so we only override the ones we need: `handleRequest()` for the outgoing request and `handleResponse()` for the incoming response.

> [!NOTE]
> Each handle method must return `true`. If it returns `false`, Spring WS stops processing the message.

```java
package com.codenotfound.ws.interceptor;

import org.springframework.ws.client.support.interceptor.ClientInterceptorAdapter;
import org.springframework.ws.context.MessageContext;

public class LogHttpHeaderClientInterceptor extends ClientInterceptorAdapter {

  @Override
  public boolean handleRequest(MessageContext messageContext) {
    HttpLoggingUtils.logMessage("Client Request Message", messageContext.getRequest());
    // return true to continue processing the request
    return true;
  }

  @Override
  public boolean handleResponse(MessageContext messageContext) {
    HttpLoggingUtils.logMessage("Client Response Message", messageContext.getResponse());
    return true;
  }
}
```

We register the interceptor on the `WebServiceTemplate` with the `additionalInterceptors()` method of the `WebServiceTemplateBuilder`. Unlike `interceptors()`, it keeps any interceptors that are already configured.

```java
  @Bean
  WebServiceTemplate webServiceTemplate(WebServiceTemplateBuilder builder,
      Jaxb2Marshaller jaxb2Marshaller, @Value("${app.ticketagent.uri}") String uri) {
    return builder.setMarshaller(jaxb2Marshaller).setUnmarshaller(jaxb2Marshaller)
        .setDefaultUri(uri)
        // register the interceptor on the WebServiceTemplate
        .additionalInterceptors(new LogHttpHeaderClientInterceptor()).build();
  }
```

## Logging the Server HTTP Headers

On the endpoint side, an interceptor implements the `EndpointInterceptor` interface. Here too, we extend the `EndpointInterceptorAdapter` base class and only override `handleRequest()` and `handleResponse()`.

```java
package com.codenotfound.ws.interceptor;

import org.springframework.ws.context.MessageContext;
import org.springframework.ws.server.endpoint.interceptor.EndpointInterceptorAdapter;

public class LogHttpHeaderEndpointInterceptor extends EndpointInterceptorAdapter {

  @Override
  public boolean handleRequest(MessageContext messageContext, Object endpoint) {
    HttpLoggingUtils.logMessage("Server Request Message", messageContext.getRequest());
    // return true to continue processing the request
    return true;
  }

  @Override
  public boolean handleResponse(MessageContext messageContext, Object endpoint) {
    HttpLoggingUtils.logMessage("Server Response Message", messageContext.getResponse());
    return true;
  }
}
```

To register the interceptor, we implement the `WsConfigurer` interface in a configuration class and override its `addInterceptors()` method. Spring WS calls this method on every `WsConfigurer` bean, and applies the interceptors in the list to all endpoints. There is no need for `@EnableWs`: the Spring Boot auto-configuration already enables Spring WS.

```java
package com.codenotfound.ws.endpoint;

import java.util.List;

import org.springframework.context.annotation.Configuration;
import org.springframework.ws.config.annotation.WsConfigurer;
import org.springframework.ws.server.EndpointInterceptor;

import com.codenotfound.ws.interceptor.LogHttpHeaderEndpointInterceptor;

@Configuration
public class WebServiceConfig implements WsConfigurer {

  @Override
  public void addInterceptors(List<EndpointInterceptor> interceptors) {
    // register the interceptor for all endpoints
    interceptors.add(new LogHttpHeaderEndpointInterceptor());
  }
}
```

> [!TIP]
> To log the SOAP messages without the HTTP headers, you don't need your own interceptor: register the `PayloadLoggingInterceptor` or `SoapEnvelopeLoggingInterceptor` of Spring WS in the same way.

## Testing the Logging of the HTTP Headers

The `SpringWsApplicationTest` starts the complete application on a free port, like in the [Hello World example](../spring-ws-hello-world/README.md#testing-the-web-service), and calls the endpoint with the client. The `OutputCaptureExtension` of Spring Boot captures the log output, so we can check that both interceptors logged the headers.

```java
  @Test
  void testListFlights(CapturedOutput output) {
    assertThat(ticketAgentClient.listFlights()).containsExactly(BigInteger.valueOf(101));

    // the client logs the headers of the SOAP message
    assertThat(output).contains("Client Request Message\nAccept: text/xml",
        "Client Response Message\n");
    // the server logs the headers of the HTTP request it received
    assertThat(output).contains("Server Request Message\n", "Host: localhost:" + PORT,
        "Server Response Message\n");
  }
```

The `HttpLoggingUtilsTest` uses a Mockito mock of a `WebServiceMessage` whose `writeTo()` method fails, and checks that the error is logged.

Open a command prompt in the project root folder and execute the following command (on Windows, use `mvnw` instead of `./mvnw`):

```bash
./mvnw test
```

Each message is logged twice: once by the client and once by the endpoint. The test output also shows the error that the `HttpLoggingUtilsTest` causes on purpose.

```text
2026-12-15T06:30:33.660+01:00  INFO 14528 --- [           main] c.c.ws.interceptor.HttpLoggingUtils      : Client Request Message
Accept: text/xml, text/html, image/gif, image/jpeg, *; q=.2, */*; q=.2
SOAPAction: ""
Content-Type: text/xml; charset=utf-8
Content-Length: 219
<SOAP-ENV:Envelope xmlns:SOAP-ENV="http://schemas.xmlsoap.org/soap/envelope/"><SOAP-ENV:Header/><SOAP-ENV:Body><ns3:listFlightsRequest xmlns:ns3="http://example.org/TicketAgent.xsd"/></SOAP-ENV:Body></SOAP-ENV:Envelope>
2026-12-15T06:30:33.767+01:00  INFO 14528 --- [io-63635-exec-1] c.c.ws.interceptor.HttpLoggingUtils      : Server Request Message
Connection: Upgrade, HTTP2-Settings
Content-Length: 219
Host: localhost:63635
HTTP2-Settings: AAEAAEAAAAIAAAAAAAMAAAAAAAQBAAAAAAUAAEAAAAYABgAA
Upgrade: h2c
User-Agent: Java-http-client/25.0.5.1
Accept: text/xml, text/html, image/gif, image/jpeg, *; q=.2, */*; q=.2
Accept-Encoding: gzip
Content-Type: text/xml; charset=utf-8
SOAPAction: ""
<SOAP-ENV:Envelope xmlns:SOAP-ENV="http://schemas.xmlsoap.org/soap/envelope/"><SOAP-ENV:Header/><SOAP-ENV:Body><ns3:listFlightsRequest xmlns:ns3="http://example.org/TicketAgent.xsd"/></SOAP-ENV:Body></SOAP-ENV:Envelope>
2026-12-15T06:30:33.781+01:00  INFO 14528 --- [io-63635-exec-1] c.c.ws.interceptor.HttpLoggingUtils      : Server Response Message
Accept: text/xml, text/html, image/gif, image/jpeg, *; q=.2, */*; q=.2
SOAPAction: ""
Content-Type: text/xml; charset=utf-8
Content-Length: 277
<SOAP-ENV:Envelope xmlns:SOAP-ENV="http://schemas.xmlsoap.org/soap/envelope/"><SOAP-ENV:Header/><SOAP-ENV:Body><ns3:listFlightsResponse xmlns:ns3="http://example.org/TicketAgent.xsd"><flightNumber>101</flightNumber></ns3:listFlightsResponse></SOAP-ENV:Body></SOAP-ENV:Envelope>
2026-12-15T06:30:33.797+01:00  INFO 14528 --- [           main] c.c.ws.interceptor.HttpLoggingUtils      : Client Response Message
accept: text/xml, text/html, image/gif, image/jpeg, *; q=.2, */*; q=.2
content-length: 277
content-type: text/xml; charset=utf-8
date: Tue, 15 Dec 2026 05:30:33 GMT
soapaction: ""
<SOAP-ENV:Envelope xmlns:SOAP-ENV="http://schemas.xmlsoap.org/soap/envelope/"><SOAP-ENV:Header/><SOAP-ENV:Body><ns3:listFlightsResponse xmlns:ns3="http://example.org/TicketAgent.xsd"><flightNumber>101</flightNumber></ns3:listFlightsResponse></SOAP-ENV:Body></SOAP-ENV:Envelope>
...
[INFO] Tests run: 2, Failures: 0, Errors: 0, Skipped: 0
[INFO]
[INFO] BUILD SUCCESS
```

Compare the client request with the server request: they don't show the same headers. Which headers you see depends on where the message comes from:

* **An incoming message** (server request, client response) is created from the HTTP request or response, so the log shows the headers that were really received. The client response even shows them in lower case, while the web server sends them capitalized.
* **An outgoing message** (client request, server response) is logged before it is sent. The log shows the headers that Spring WS sets on the message, but not the ones that are added while sending. The client request has no `Host` and `User-Agent` headers, and none of the HTTP/2 upgrade headers that the JDK `HttpClient` adds. The server response has no `Date` header, which the web server adds.

> [!TIP]
> To see the outgoing headers exactly as they are sent, look at them on the receiving side, as we did here, or use a tool that shows the HTTP traffic, like a proxy.

In this tutorial you learned how to log the HTTP headers of the messages that a Spring WS client and endpoint send and receive, using a client interceptor and an endpoint interceptor.

Next: learn how to stop a client from waiting forever on a slow web service, in the [Spring WS Client Timeout Example](../spring-ws-client-timeout/README.md).

If you found this sample useful or have a question you would like to ask, [open an issue or start a discussion on GitHub](https://github.com/code-not-found/spring-ws/issues).
