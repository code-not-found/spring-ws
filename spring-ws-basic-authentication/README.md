# Spring WS Basic Authentication Example

_This tutorial is also on [codenotfound.com](https://codenotfound.com/blog/spring-ws-basic-authentication/)._

In this tutorial, you're going to learn how to secure a [Spring Web Services](https://spring.io/projects/spring-ws) endpoint with basic authentication, and how to send the username and password from a Spring WS client. We use [Spring Boot](https://spring.io/projects/spring-boot), [Spring Security](https://spring.io/projects/spring-security) and [Maven](https://maven.apache.org/).

Let's get started.

> [!TIP]
> If you want to learn more about Spring WS, head over to the [Spring WS tutorials page](../README.md).

## What is Basic Authentication?

[Basic authentication](https://en.wikipedia.org/wiki/Basic_access_authentication) is a way for an HTTP client to send a username and password with a request. The client sends them in the `Authorization` header, which is built as follows:

1. Combine the username and password with a single colon: `codenotfound:p455w0rd`.
2. Encode the result with [Base64](https://datatracker.ietf.org/doc/html/rfc4648#section-4): `Y29kZW5vdGZvdW5kOnA0NTV3MHJk`.
3. Put the authentication scheme and a space in front of it: `Basic Y29kZW5vdGZvdW5kOnA0NTV3MHJk`.

> [!WARNING]
> Base64 is an encoding, not an encryption: anyone who sees the header can decode the password. Always combine basic authentication with HTTPS, as shown in the [Spring WS HTTPS Example](../spring-ws-https/README.md).

When a request has no valid credentials, the server answers with HTTP status `401 Unauthorized`:

```mermaid
flowchart TD
    A[TicketAgentClient] -->|request with Authorization header| B[Spring Security filter]
    B -->|valid username and password| C[TicketAgentEndpoint]
    B -->|missing or invalid| D[401 Unauthorized]
```

## General Project Overview

Tools used:

* Spring WS 5.1 (managed by Spring Boot)
* Spring Security 7.2 (managed by Spring Boot)
* Spring Boot 4.2
* Java 25
* Maven 3.10 (provided by the Maven wrapper)

The setup of the project is based on the [Spring WS Hello World Example](../spring-ws-hello-world/README.md), so check that tutorial for an explanation of the `pom.xml`, the code generation and the Spring Boot configuration. Instead of the Hello World WSDL, we use the `ticketagent.wsdl` from the [W3C WSDL 1.1 specification](https://www.w3.org/TR/wsdl11elementidentifiers/#Iri-ref-ex), like in the [Spring WS SOAPAction Header Example](../spring-ws-soapaction-header/README.md).

To secure the endpoint, we add the Spring Boot security starter to the `pom.xml`:

```xml
    <dependency>
      <groupId>org.springframework.boot</groupId>
      <artifactId>spring-boot-starter-security</artifactId>
    </dependency>
```

The project has the following directory structure:

```text
spring-ws-basic-authentication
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
    │   │       │   ├── BasicAuthenticationClientInterceptor.java
    │   │       │   ├── ClientConfig.java
    │   │       │   └── TicketAgentClient.java
    │   │       └── endpoint
    │   │           ├── TicketAgentEndpoint.java
    │   │           └── WebSecurityConfig.java
    │   └── resources
    │       ├── application.yml
    │       └── wsdl
    │           └── ticketagent.wsdl
    └── test
        └── java/com/codenotfound
            ├── SpringWsApplicationTest.java
            ├── SpringWsApplicationWrongPasswordTest.java
            └── ws
                └── client
                    └── BasicAuthenticationClientInterceptorTest.java
```

## Securing the Endpoint

With Spring Security on the classpath, Spring Boot secures all HTTP endpoints of the application, including our web service. It creates a single user, with the name and password from the `spring.security.user` properties:

```yaml
  security:
    # the only user that can call the web service
    user:
      name: codenotfound
      password: p455w0rd
```

> [!CAUTION]
> Don't put real passwords in the `application.yml`. Pass them in as an environment variable, like `SPRING_SECURITY_USER_PASSWORD`, or load them from a secret store.

The default security configuration of Spring Boot is meant for browsers. It protects every `POST` request against [cross-site request forgery](https://docs.spring.io/spring-security/reference/servlet/exploits/csrf.html) (CSRF), with a token that a web page receives from the server. A web service client has no such token, so Spring Security rejects every SOAP request, even with the right password.

We replace the defaults with our own `SecurityFilterChain`:

* Every request needs an authenticated user, who logs in with HTTP basic authentication.
* No HTTP session is created: the client sends its credentials with every request.
* The CSRF protection does not apply to the web service path. The Spring Security documentation [recommends this](https://docs.spring.io/spring-security/reference/features/exploits/csrf.html#csrf-when) for services that are only used by non-browser clients. Code analyzers such as SonarQube flag this as a security issue, so the `// NOSONAR` comment marks it as reviewed.

```java
@Configuration
public class WebSecurityConfig {

  @Bean
  SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
    return http
        // every request needs an authenticated user
        .authorizeHttpRequests(requests -> requests.anyRequest().authenticated())
        // the client authenticates with HTTP basic authentication
        .httpBasic(Customizer.withDefaults())
        // the client sends its credentials with every request: no HTTP session needed
        .sessionManagement(
            session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        // CSRF protection is for browsers: a web service client has no CSRF token. Only SOAP
        // clients call this path, never a browser, so ignoring CSRF is safe (Sonar java:S4502)
        .csrf(csrf -> csrf.ignoringRequestMatchers("/codenotfound/ws/**")) // NOSONAR
        .build();
  }
}
```

The endpoint itself doesn't change. To show who called it, it logs the name of the authenticated user, which Spring Security keeps in the `SecurityContext`:

```java
    // Spring Security keeps the authenticated user in the SecurityContext
    LOGGER.info("Endpoint called by user={}",
        SecurityContextHolder.getContext().getAuthentication().getName());
```

## Sending the Credentials from the Client

The client has to add the `Authorization` header to every request. A `ClientInterceptor` is called for every request of a `WebServiceTemplate`, just before it is sent. At that moment, the `TransportContextHolder` holds the connection over which the request goes out. If the connection supports headers, like an HTTP connection does, we add the header to it.

The `encodeBasicAuth()` method of the Spring `HttpHeaders` class combines and encodes the username and password.

```java
public class BasicAuthenticationClientInterceptor extends ClientInterceptorAdapter {

  private final String authorization;

  public BasicAuthenticationClientInterceptor(String username, String password) {
    // "Basic " followed by the Base64 encoded "username:password"
    this.authorization =
        "Basic " + HttpHeaders.encodeBasicAuth(username, password, StandardCharsets.UTF_8);
  }

  @Override
  public boolean handleRequest(MessageContext messageContext) {
    // the connection over which the WebServiceTemplate sends the current request
    if (TransportContextHolder.getTransportContext()
        .getConnection() instanceof HeadersAwareSenderWebServiceConnection connection) {
      try {
        connection.addRequestHeader(HttpHeaders.AUTHORIZATION, authorization);
      } catch (IOException e) {
        throw new WebServiceIOException("Unable to add the Authorization header", e);
      }
    }
    return true;
  }
}
```

The credentials of the client are properties in the `application.yml`:

```yaml
app:
  ticketagent:
    # address of the Ticket Agent web service, used by the client
    uri: http://localhost:${server.port}/codenotfound/ws/ticketagent
    # credentials that the client sends with every request
    username: codenotfound
    password: p455w0rd
```

In the `ClientConfig`, we register the interceptor on the `WebServiceTemplate`, like in the [Spring WS Log HTTP Headers Example](../spring-ws-log-http-headers/README.md):

```java
  @Bean
  WebServiceTemplate webServiceTemplate(WebServiceTemplateBuilder builder,
      Jaxb2Marshaller jaxb2Marshaller, @Value("${app.ticketagent.uri}") String uri,
      @Value("${app.ticketagent.username}") String username,
      @Value("${app.ticketagent.password}") String password) {
    return builder.setMarshaller(jaxb2Marshaller).setUnmarshaller(jaxb2Marshaller)
        .setDefaultUri(uri)
        // add the Authorization header to every request
        .additionalInterceptors(new BasicAuthenticationClientInterceptor(username, password))
        .build();
  }
```

> [!NOTE]
> The interceptor works with every HTTP client library that Spring Boot supports, so there is no need for a separate Apache HttpClient version of this example anymore.

## Testing the Basic Authentication

The `SpringWsApplicationTest` starts the complete application on a free port, like in the [Hello World example](../spring-ws-hello-world/README.md#testing-the-web-service), and checks that the client receives flight 101.

The `SpringWsApplicationWrongPasswordTest` does the same, but overrides the password of the client. The server answers with a `401`, which the `WebServiceTemplate` throws as a `WebServiceTransportException`:

```java
// the client sends a different password than the one the server expects
@SpringBootTest(webEnvironment = WebEnvironment.DEFINED_PORT,
    properties = "app.ticketagent.password=wrong")
class SpringWsApplicationWrongPasswordTest {

  private static final int PORT = TestSocketUtils.findAvailableTcpPort();

  @DynamicPropertySource
  static void serverPort(DynamicPropertyRegistry registry) {
    registry.add("server.port", () -> PORT);
  }

  @Autowired
  private TicketAgentClient ticketAgentClient;

  @Test
  void testListFlightsWithWrongPassword() {
    assertThatThrownBy(() -> ticketAgentClient.listFlights())
        .isInstanceOf(WebServiceTransportException.class).hasMessage("Unauthorized [401]");
  }
}
```

The `BasicAuthenticationClientInterceptorTest` tests the interceptor on its own, with a Mockito mock of the connection. It checks that the interceptor adds the `Authorization` header with the encoded credentials from the start of this tutorial.

Open a command prompt in the project root folder and execute the following command (on Windows, use `mvnw` instead of `./mvnw`):

```bash
./mvnw test
```

The result is a successful build, in which the endpoint logs the user that called it:

```text
2026-12-15T06:47:21.230+01:00  INFO 6440 --- [io-26401-exec-1] c.c.ws.endpoint.TicketAgentEndpoint      : Endpoint called by user=codenotfound
2026-12-15T06:47:21.248+01:00  INFO 6440 --- [           main] c.c.ws.client.TicketAgentClient          : Client received flights=[101]
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 2.580 s -- in com.codenotfound.SpringWsApplicationTest
[INFO] Running com.codenotfound.SpringWsApplicationWrongPasswordTest
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.320 s -- in com.codenotfound.SpringWsApplicationWrongPasswordTest
[INFO] Running com.codenotfound.ws.client.BasicAuthenticationClientInterceptorTest
[INFO] Tests run: 3, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.139 s -- in com.codenotfound.ws.client.BasicAuthenticationClientInterceptorTest
[INFO]
[INFO] Results:
[INFO]
[INFO] Tests run: 5, Failures: 0, Errors: 0, Skipped: 0
[INFO]
[INFO] BUILD SUCCESS
```

## Trying It Out

Start the application with `./mvnw spring-boot:run`, and send a request without credentials with `curl`:

```bash
curl -i -H "Content-Type: text/xml" -d '<soapenv:Envelope xmlns:soapenv="http://schemas.xmlsoap.org/soap/envelope/" xmlns:tic="http://example.org/TicketAgent.xsd"><soapenv:Body><tic:listFlightsRequest/></soapenv:Body></soapenv:Envelope>' http://localhost:8080/codenotfound/ws/ticketagent
```

Spring Security answers with a `401`, and the `WWW-Authenticate` header tells the client to use basic authentication:

```text
HTTP/1.1 401
WWW-Authenticate: Basic realm="Realm", charset="UTF-8"
```

Add the credentials with `-u codenotfound:p455w0rd`, and the endpoint answers with flight 101:

```text
<SOAP-ENV:Envelope xmlns:SOAP-ENV="http://schemas.xmlsoap.org/soap/envelope/"><SOAP-ENV:Header/><SOAP-ENV:Body><ns3:listFlightsResponse xmlns:ns3="http://example.org/TicketAgent.xsd"><flightNumber>101</flightNumber></ns3:listFlightsResponse></SOAP-ENV:Body></SOAP-ENV:Envelope>
```

In this tutorial you learned how to secure a Spring WS endpoint with basic authentication using Spring Security, and how to send the credentials from a Spring WS client with an interceptor.

Next: learn how to encrypt the messages between client and server, in the [Spring WS HTTPS Example](../spring-ws-https/README.md).

If you found this sample useful or have a question you would like to ask, [open an issue or start a discussion on GitHub](https://github.com/code-not-found/spring-ws/issues).
