# Spring WS WSDL URL Redirect Example

_This tutorial is also on [codenotfound.com](https://codenotfound.com/blog/spring-ws-wsdl-url-redirect/)._

In this tutorial, you're going to learn how to make the WSDL of a [Spring Web Services](https://spring.io/projects/spring-ws) web service also available at the `?wsdl` address, using a servlet filter, [Spring Boot](https://spring.io/projects/spring-boot) and [Maven](https://maven.apache.org/).

Let's get started.

> [!TIP]
> If you want to learn more about Spring WS, head over to the [Spring WS tutorials page](../README.md).

## Why a `?wsdl` Address?

Many SOAP stacks, like the JAX-WS implementations and [Apache CXF](https://cxf.apache.org/), publish the WSDL of a service at the service address followed by `?wsdl`. Many people and tools expect to find it there. For a service at `http://localhost:8080/codenotfound/ws/helloworld`, that is `http://localhost:8080/codenotfound/ws/helloworld?wsdl`.

Spring WS publishes the WSDL at another address: under the path of its servlet, with the name of the WSDL file. As we saw in the [Spring WS Hello World Example](../spring-ws-hello-world/README.md), this is `http://localhost:8080/codenotfound/ws/helloworld.wsdl`. A `GET` of the `?wsdl` address ends with an HTTP `405 Method Not Allowed`, because the service itself only accepts `POST` requests with a SOAP message.

We fix this with a filter that **redirects** `?wsdl` requests to the `.wsdl` address:

```mermaid
flowchart TD
    A[SOAP tool or browser] -->|GET .../helloworld?wsdl| B[WsdlRedirectFilter]
    B -->|302 Found, Location: .../helloworld.wsdl| A
    A -->|GET .../helloworld.wsdl| C[MessageDispatcherServlet]
    C -->|helloworld.wsdl| A
```

## General Project Overview

Tools used:

* Spring WS 5.1 (managed by Spring Boot)
* Spring Boot 4.2
* Java 25
* Maven 3.10 (provided by the Maven wrapper)

This example builds on the [Spring WS Hello World Example](../spring-ws-hello-world/README.md). The `pom.xml`, the WSDL, the endpoint, the client and the `application.yml` are the same, so check that tutorial for an explanation. The only additions are the `WsdlRedirectFilter` and its tests.

```text
spring-ws-wsdl-url-redirect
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
    │   │       │   └── HelloWorldClient.java
    │   │       └── endpoint
    │   │           ├── HelloWorldEndpoint.java
    │   │           └── WsdlRedirectFilter.java
    │   └── resources
    │       ├── application.yml
    │       └── wsdl
    │           └── helloworld.wsdl
    └── test
        └── java/com/codenotfound
            └── SpringWsApplicationTest.java
```

## Creating the Redirect Filter

A [servlet filter](https://jakarta.ee/specifications/servlet/) sees every HTTP request before the servlet that handles it, so it can also answer a request itself.

The `WsdlRedirectFilter` extends Spring's `OncePerRequestFilter`, a base class that makes sure the filter runs only once per request. When it receives a `GET` request with the `wsdl` query string (in any case, so `?WSDL` works too), it sends a redirect to the same address with `.wsdl` appended. All other requests, like the SOAP requests to the service, continue to the `MessageDispatcherServlet` unchanged.

Because the class is annotated with `@Component`, Spring finds it during component scanning. Spring Boot registers every `Filter` bean with the embedded web server, for all requests: there is nothing else to configure.

```java
package com.codenotfound.ws.endpoint;

import java.io.IOException;

import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Component
public class WsdlRedirectFilter extends OncePerRequestFilter {

  @Override
  protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
      FilterChain filterChain) throws ServletException, IOException {
    if ("GET".equals(request.getMethod()) && "wsdl".equalsIgnoreCase(request.getQueryString())) {
      // redirect <service address>?wsdl to <service address>.wsdl
      response.sendRedirect(request.getRequestURI() + ".wsdl");
    } else {
      filterChain.doFilter(request, response);
    }
  }
}
```

> [!NOTE]
> The filter assumes that the WSDL file has the same name as the last part of the service address: `helloworld.wsdl` for `.../helloworld`. Spring WS does not look at the address to find the endpoint, it uses the content of the SOAP message. This means you are free to choose the service address in the `soap:address` of your WSDL, so you can always make it match the file name.

## Testing the Redirect

The `SpringWsApplicationTest` starts the application on a free port, exactly like in the [Hello World example](../spring-ws-hello-world/README.md#testing-the-web-service). Next to `testSayHello()`, which shows that the SOAP requests still reach the endpoint, it contains two new test cases:

* `testWsdlUrlIsRedirected()` calls the `?wsdl` address without following redirects, and checks that the response is a `302 Found` redirect to the `.wsdl` address. It is a parameterized test that runs once for `?wsdl` and once for `?WSDL`.
* `testWsdlIsAvailableAtWsdlUrl()` calls the `?wsdl` address and follows the redirect, as a browser or SOAP tool would, and checks that the result is the Hello World WSDL.

To control whether redirects are followed, we create the `RestClient` on top of a JDK `HttpClient` with the redirect policy we need.

```java
package com.codenotfound;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpClient;
import java.net.http.HttpClient.Redirect;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.util.TestSocketUtils;
import org.springframework.web.client.RestClient;

import com.codenotfound.ws.client.HelloWorldClient;

@SpringBootTest(webEnvironment = WebEnvironment.DEFINED_PORT)
class SpringWsApplicationTest {

  // a free port instead of 8080, so the test also runs when something else uses port 8080
  private static final int PORT = TestSocketUtils.findAvailableTcpPort();

  @DynamicPropertySource
  static void serverPort(DynamicPropertyRegistry registry) {
    registry.add("server.port", () -> PORT);
  }

  @Autowired
  private HelloWorldClient helloWorldClient;

  @Value("${app.helloworld.uri}")
  private String uri;

  @Test
  void testSayHello() {
    assertThat(helloWorldClient.sayHello("John", "Doe")).isEqualTo("Hello John Doe!");
  }

  @ParameterizedTest
  @ValueSource(strings = {"wsdl", "WSDL"})
  void testWsdlUrlIsRedirected(String query) {
    ResponseEntity<Void> response =
        restClient(Redirect.NEVER).get().uri(uri + "?" + query).retrieve().toBodilessEntity();

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FOUND);
    assertThat(response.getHeaders().getLocation())
        .hasToString("/codenotfound/ws/helloworld.wsdl");
  }

  @Test
  void testWsdlIsAvailableAtWsdlUrl() {
    String wsdl = restClient(Redirect.NORMAL).get().uri(uri + "?wsdl").retrieve().body(String.class);

    assertThat(wsdl).contains("<wsdl:service name=\"HelloWorld_Service\">");
  }

  private static RestClient restClient(Redirect redirect) {
    HttpClient httpClient = HttpClient.newBuilder().followRedirects(redirect).build();
    return RestClient.builder().requestFactory(new JdkClientHttpRequestFactory(httpClient)).build();
  }
}
```

> [!NOTE]
> The `Location` header contains a path without host and port. Tomcat, the embedded web server, sends relative redirects by default. Browsers and HTTP clients resolve them against the address they called.

Open a command prompt in the project root folder and execute the following command (on Windows, use `mvnw` instead of `./mvnw`):

```bash
./mvnw test
```

The result is a successful build in which all four test cases pass:

```text
2026-12-14T22:50:46.449+01:00  INFO 22956 --- [           main] c.codenotfound.SpringWsApplicationTest   : Started SpringWsApplicationTest in 1.392 seconds (process running for 2.265)
2026-12-14T22:50:46.929+01:00  INFO 22956 --- [           main] c.c.ws.client.HelloWorldClient           : Client sending person[firstName=John,lastName=Doe]
2026-12-14T22:50:47.110+01:00  INFO 22956 --- [io-21583-exec-1] c.c.ws.endpoint.HelloWorldEndpoint       : Endpoint received person[firstName=John,lastName=Doe]
2026-12-14T22:50:47.111+01:00  INFO 22956 --- [io-21583-exec-1] c.c.ws.endpoint.HelloWorldEndpoint       : Endpoint sending greeting='Hello John Doe!'
2026-12-14T22:50:47.132+01:00  INFO 22956 --- [           main] c.c.ws.client.HelloWorldClient           : Client received greeting='Hello John Doe!'
[INFO] Tests run: 4, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 2.540 s -- in com.codenotfound.SpringWsApplicationTest
[INFO]
[INFO] Results:
[INFO]
[INFO] Tests run: 4, Failures: 0, Errors: 0, Skipped: 0
[INFO]
[INFO] BUILD SUCCESS
```

## Trying It Out

Start the application with the following command:

```bash
./mvnw spring-boot:run
```

Open [http://localhost:8080/codenotfound/ws/helloworld?wsdl](http://localhost:8080/codenotfound/ws/helloworld?wsdl) in a browser: it follows the redirect and shows the WSDL. To see the redirect itself, use `curl` with the `-i` option, which prints the response headers:

```bash
curl -i "http://localhost:8080/codenotfound/ws/helloworld?wsdl"
```

```text
HTTP/1.1 302
Location: /codenotfound/ws/helloworld.wsdl
Content-Length: 0
Date: Mon, 14 Dec 2026 21:50:53 GMT
```

Add the `-L` option to make `curl` follow the redirect, and you get the WSDL.

In this tutorial you learned how to make the WSDL of a Spring WS web service available at the `?wsdl` address with a servlet filter, and how to test the redirect.

Next: learn how to set the SOAPAction HTTP header on the client and use it to route requests in the endpoint, in the [Spring WS SOAPAction Header Example](../spring-ws-soapaction-header/README.md).

If you found this sample useful or have a question you would like to ask, [open an issue or start a discussion on GitHub](https://github.com/code-not-found/spring-ws/issues).
