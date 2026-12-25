# Spring WS Client Timeout Example

_This tutorial is also on [codenotfound.com](https://codenotfound.com/blog/spring-ws-client-timeout/)._

In this tutorial, you're going to learn how to set a timeout on a [Spring Web Services](https://spring.io/projects/spring-ws) client, and how to handle the exception when the timeout occurs. We use [Spring Boot](https://spring.io/projects/spring-boot) and [Maven](https://maven.apache.org/).

Let's get started.

> [!TIP]
> If you want to learn more about Spring WS, head over to the [Spring WS tutorials page](../README.md).

## Why Set a Client Timeout?

When a web service takes a long time to answer, a client without a timeout keeps waiting, and the thread that made the call is blocked all that time. A timeout limits how long the client waits. There are two of them:

* The **connect timeout** is how long the client waits for a connection to the server.
* The **read timeout** is how long the client waits for a response, once the request is sent.

In this example, the endpoint waits 5 seconds before it answers, while the client only waits 2 seconds:

```mermaid
flowchart TD
    A[TicketAgentClient] -->|listFlightsRequest| B[TicketAgentEndpoint]
    B -->|waits 5 seconds| C{Response within 2 seconds?}
    C -->|yes| D[client returns the flights]
    C -->|no| E[read timeout: client returns an empty list]
```

## General Project Overview

Tools used:

* Spring WS 5.1 (managed by Spring Boot)
* Spring Boot 4.2
* Java 25
* Maven 3.10 (provided by the Maven wrapper)

The setup of the project is based on the [Spring WS Hello World Example](../spring-ws-hello-world/README.md), so check that tutorial for an explanation of the `pom.xml`, the code generation and the Spring Boot configuration. Instead of the Hello World WSDL, we use the `ticketagent.wsdl` from the [W3C WSDL 1.1 specification](https://www.w3.org/TR/wsdl11elementidentifiers/#Iri-ref-ex), like in the [Spring WS SOAPAction Header Example](../spring-ws-soapaction-header/README.md).

The project has the following directory structure:

```text
spring-ws-client-timeout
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
            ├── SpringWsApplicationNoDelayTest.java
            └── SpringWsApplicationTest.java
```

The timeouts, and the delay of the endpoint, are properties in the `application.yml`. Spring Boot converts values like `2s` to a `Duration`.

```yaml
app:
  ticketagent:
    # address of the Ticket Agent web service, used by the client
    uri: http://localhost:${server.port}/codenotfound/ws/ticketagent
    # how long the client waits for a connection to the server
    connect-timeout: 2s
    # how long the client waits for a response, once the request is sent
    read-timeout: 2s
    # simulates a slow web service: the endpoint waits this long before it answers
    delay: 5s
```

## Simulating a Slow Web Service

The `TicketAgentEndpoint` waits for the configured delay before it answers with flight 101:

```java
@Endpoint
public class TicketAgentEndpoint {

  private static final Logger LOGGER = LoggerFactory.getLogger(TicketAgentEndpoint.class);

  private final Duration delay;

  public TicketAgentEndpoint(@Value("${app.ticketagent.delay}") Duration delay) {
    this.delay = delay;
  }

  @PayloadRoot(namespace = "http://example.org/TicketAgent.xsd", localPart = "listFlightsRequest")
  @ResponsePayload
  public JAXBElement<TFlightsResponse> listFlights(
      @RequestPayload JAXBElement<TListFlights> request) throws InterruptedException {
    // wait before answering, to simulate a slow web service
    LOGGER.info("Endpoint waiting {} ms before it answers", delay.toMillis());
    Thread.sleep(delay.toMillis());

    ObjectFactory factory = new ObjectFactory();
    TFlightsResponse tFlightsResponse = factory.createTFlightsResponse();
    tFlightsResponse.getFlightNumber().add(BigInteger.valueOf(101));

    LOGGER.info("Endpoint answering with flight 101");
    return factory.createListFlightsResponse(tFlightsResponse);
  }
}
```

## Setting the Client Timeout

A `WebServiceTemplate` sends its messages with a `WebServiceMessageSender`. The `WebServiceTemplateBuilder` of Spring Boot creates one that uses an HTTP client library: the first one it finds on the classpath, like [Apache HttpClient 5](https://hc.apache.org/), or else the `HttpClient` of the JDK.

To give this sender our timeouts, we create `HttpClientSettings` with the connect and read timeout, and pass them to `WebServiceMessageSenderFactory.http()`. The `httpMessageSenderFactory()` method of the builder then uses this factory to create the sender.

```java
  @Bean
  WebServiceTemplate webServiceTemplate(WebServiceTemplateBuilder builder,
      Jaxb2Marshaller jaxb2Marshaller, @Value("${app.ticketagent.uri}") String uri,
      @Value("${app.ticketagent.connect-timeout}") Duration connectTimeout,
      @Value("${app.ticketagent.read-timeout}") Duration readTimeout) {
    HttpClientSettings settings =
        HttpClientSettings.defaults().withTimeouts(connectTimeout, readTimeout);

    return builder.setMarshaller(jaxb2Marshaller).setUnmarshaller(jaxb2Marshaller)
        .setDefaultUri(uri)
        // send the messages with an HTTP client that uses the timeouts
        .httpMessageSenderFactory(WebServiceMessageSenderFactory.http(settings)).build();
  }
```

The same code works for every HTTP client library, so there is no need for a separate sender class per library anymore. Add the Apache HttpClient 5 dependency, for example, and Spring Boot uses it with the same timeouts:

<!-- readme-check: skip -->
```xml
    <dependency>
      <groupId>org.apache.httpcomponents.client5</groupId>
      <artifactId>httpclient5</artifactId>
    </dependency>
```

> [!TIP]
> If all HTTP clients of your application can use the same timeouts, you don't need any code: set the `spring.http.clients.connect-timeout` and `spring.http.clients.read-timeout` properties. Spring Boot applies them to the `WebServiceTemplateBuilder`, and to other HTTP clients like the `RestClient`.

## Handling the Timeout

When a timeout occurs, the `WebServiceTemplate` throws a `WebServiceIOException`: a timeout is an I/O error. The `TicketAgentClient` catches it, logs the cause and returns an empty list of flights. Which fallback makes sense depends on your application: you could also retry, or throw an exception of your own.

```java
  @SuppressWarnings("unchecked")
  public List<BigInteger> listFlights() {
    ObjectFactory factory = new ObjectFactory();
    JAXBElement<TListFlights> request =
        factory.createListFlightsRequest(factory.createTListFlights());

    try {
      JAXBElement<TFlightsResponse> response =
          (JAXBElement<TFlightsResponse>) webServiceTemplate.marshalSendAndReceive(request);
      LOGGER.info("Client received flights={}", response.getValue().getFlightNumber());
      return response.getValue().getFlightNumber();
    } catch (WebServiceIOException e) {
      // a timeout is an I/O error: return no flights instead of failing
      LOGGER.error("Client unable to list the flights: {}", e.getMostSpecificCause().toString());
      return List.of();
    }
  }
```

The cause depends on the HTTP client library. The JDK `HttpClient` throws a `java.net.http.HttpTimeoutException: Request cancelled`, Apache HttpClient 5 a `java.net.SocketTimeoutException: Read timed out`.

> [!NOTE]
> The timeout only stops the client from waiting. The endpoint does not know that the client gave up, and still finishes its work.

## Testing the Client Timeout

The `SpringWsApplicationTest` starts the complete application on a free port, like in the [Hello World example](../spring-ws-hello-world/README.md#testing-the-web-service). The endpoint waits 5 seconds, so the client times out after 2 seconds and returns an empty list. We also check how long the call took: at least the 2 seconds of the read timeout, but less than the 5 seconds of the delay.

```java
  @Test
  void testListFlightsTimesOut() {
    Instant start = Instant.now();

    // the endpoint waits 5 seconds, the client only 2
    assertThat(ticketAgentClient.listFlights()).isEmpty();

    // the client stopped waiting after the read timeout, before the endpoint answered
    assertThat(Duration.between(start, Instant.now())).isBetween(Duration.ofSeconds(2),
        Duration.ofSeconds(5));
  }
```

The `SpringWsApplicationNoDelayTest` sets the delay to 0 seconds, and checks that the client receives flight 101 when the endpoint answers in time:

```java
// the endpoint answers right away, well within the timeout
@SpringBootTest(webEnvironment = WebEnvironment.DEFINED_PORT,
    properties = "app.ticketagent.delay=0s")
class SpringWsApplicationNoDelayTest {
```

Open a command prompt in the project root folder and execute the following command (on Windows, use `mvnw` instead of `./mvnw`):

```bash
./mvnw test
```

The result is a successful build. In the second test, the client gives up 2 seconds after the endpoint started waiting:

```text
2026-12-15T06:37:25.709+01:00  INFO 2372 --- [io-59474-exec-1] c.c.ws.endpoint.TicketAgentEndpoint      : Endpoint waiting 0 ms before it answers
2026-12-15T06:37:25.710+01:00  INFO 2372 --- [io-59474-exec-1] c.c.ws.endpoint.TicketAgentEndpoint      : Endpoint answering with flight 101
2026-12-15T06:37:25.732+01:00  INFO 2372 --- [           main] c.c.ws.client.TicketAgentClient          : Client received flights=[101]
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 2.723 s -- in com.codenotfound.SpringWsApplicationNoDelayTest
2026-12-15T06:37:26.068+01:00  INFO 2372 --- [io-32428-exec-1] c.c.ws.endpoint.TicketAgentEndpoint      : Endpoint waiting 5000 ms before it answers
2026-12-15T06:37:28.061+01:00 ERROR 2372 --- [           main] c.c.ws.client.TicketAgentClient          : Client unable to list the flights: java.net.http.HttpTimeoutException: Request cancelled
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 2.270 s -- in com.codenotfound.SpringWsApplicationTest
[INFO]
[INFO] Results:
[INFO]
[INFO] Tests run: 2, Failures: 0, Errors: 0, Skipped: 0
[INFO]
[INFO] BUILD SUCCESS
```

Remove the timeouts from the `ClientConfig`, and the client waits the full 5 seconds and receives flight 101: the timeout test fails.

In this tutorial you learned how to set a connect and read timeout on a Spring WS client, for any HTTP client library, and how to handle the exception when a timeout occurs.

Next: learn how to read only the data you need with XPath, so that client and endpoint keep working when the messages change, in the [Spring WS Tolerant Reader Example](../spring-ws-tolerant-reader/README.md).

If you found this sample useful or have a question you would like to ask, [open an issue or start a discussion on GitHub](https://github.com/code-not-found/spring-ws/issues).
