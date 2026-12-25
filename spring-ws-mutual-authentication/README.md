# Spring WS Mutual Authentication Example

_This tutorial is also on [codenotfound.com](https://codenotfound.com/blog/spring-ws-mutual-authentication/)._

In this tutorial, you're going to learn how to set up mutual authentication between a [Spring Web Services](https://spring.io/projects/spring-ws) client and endpoint: both prove their identity with a certificate. We use the SSL bundles of [Spring Boot](https://spring.io/projects/spring-boot), and [Maven](https://maven.apache.org/).

Let's get started.

> [!TIP]
> If you want to learn more about Spring WS, head over to the [Spring WS tutorials page](../README.md).

## What is Mutual Authentication?

With HTTPS, the server proves its identity to the client with a certificate, as shown in the [Spring WS HTTPS Example](../spring-ws-https/README.md). With [mutual authentication](https://en.wikipedia.org/wiki/Mutual_authentication), also called two-way TLS or mutual TLS (mTLS), the client also proves its identity to the server with a certificate. Both happen during the TLS handshake, before any message is sent.

So both sides need a key store with their own private key and certificate, and a trust store with the certificate of the other side:

```mermaid
flowchart TD
    A[TicketAgentClient] -->|TLS handshake| B[Tomcat]
    B -->|server certificate| A
    A -->|checks it against client-truststore.p12| A
    A -->|client certificate| B
    B -->|checks it against server-truststore.p12| B
    B -->|both trusted: encrypted SOAP messages| C[TicketAgentEndpoint]
```

## General Project Overview

Tools used:

* Spring WS 5.1 (managed by Spring Boot)
* Spring Boot 4.2
* Java 25
* Maven 3.10 (provided by the Maven wrapper)

The project is based on the [Spring WS HTTPS Example](../spring-ws-https/README.md), so check that tutorial first. We only explain what is added for the client certificate.

The project has the following directory structure:

```text
spring-ws-mutual-authentication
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
    │       ├── ssl
    │       │   ├── client-keystore.p12
    │       │   ├── client-truststore.p12
    │       │   ├── client.crt
    │       │   ├── server-keystore.p12
    │       │   ├── server-truststore.p12
    │       │   └── server.crt
    │       └── wsdl
    │           └── ticketagent.wsdl
    └── test
        └── java/com/codenotfound
            └── SpringWsApplicationTest.java
```

## Creating the Key Stores and Trust Stores

The `server-keystore.p12` and `client-truststore.p12` are created exactly like in the [HTTPS example](../spring-ws-https/README.md#creating-the-key-store-and-trust-store). For the client, we do the same in the other direction. We generate a key pair and a self-signed certificate for the client in `client-keystore.p12`, export the certificate to `client.crt`, and import it in the trust store of the server, `server-truststore.p12`:

<!-- readme-check: skip -->
```bash
keytool -genkeypair -alias client -keyalg RSA -keysize 2048 -validity 3650 \
  -dname "CN=client" \
  -keystore client-keystore.p12 -storetype PKCS12 -storepass client-keystore-p455w0rd
keytool -exportcert -alias client -keystore client-keystore.p12 \
  -storepass client-keystore-p455w0rd -rfc -file client.crt
keytool -importcert -alias client -file client.crt -noprompt \
  -keystore server-truststore.p12 -storetype PKCS12 -storepass server-truststore-p455w0rd
```

The certificate of the client doesn't need a host name: the server doesn't connect to the client, it only checks that it trusts the certificate.

## Configuring the SSL Bundles

Each SSL bundle now has both a key store and a trust store:

```yaml
  ssl:
    bundle:
      jks:
        server:
          # the private key and certificate of the server
          keystore:
            location: classpath:ssl/server-keystore.p12
            password: server-keystore-p455w0rd
            type: PKCS12
          # the certificate of the client
          truststore:
            location: classpath:ssl/server-truststore.p12
            password: server-truststore-p455w0rd
            type: PKCS12
        client:
          # the private key and certificate of the client
          keystore:
            location: classpath:ssl/client-keystore.p12
            password: client-keystore-p455w0rd
            type: PKCS12
          # the certificate of the server
          truststore:
            location: classpath:ssl/client-truststore.p12
            password: client-truststore-p455w0rd
            type: PKCS12
```

> [!CAUTION]
> Don't put real passwords in the `application.yml`. Pass them in as environment variables, or load them from a secret store.

## Requiring a Client Certificate on the Server

By default, Tomcat doesn't ask the client for a certificate. With `server.ssl.client-auth` set to `need`, it requires one, and refuses the TLS handshake when the client doesn't send a certificate that is in the trust store of the `server` bundle:

```yaml
server:
  port: 8443
  ssl:
    # the SSL bundle with the key store and trust store of the server
    bundle: server
    # the client must present a certificate that the server trusts
    client-auth: need
```

> [!TIP]
> With `want` instead of `need`, Tomcat asks for a certificate, but also accepts clients without one. Your code then decides what such a client may do.

The endpoint can find out which client called it. The servlet container puts the certificate chain of the client in the `jakarta.servlet.request.X509Certificate` attribute of the HTTP request. We get the request from the `HttpServletConnection` in the `TransportContextHolder`, and log the subject of the client certificate:

```java
    // the servlet container puts the certificate chain of the client in a request attribute
    HttpServletRequest httpServletRequest =
        ((HttpServletConnection) TransportContextHolder.getTransportContext().getConnection())
            .getHttpServletRequest();
    X509Certificate[] certificates = (X509Certificate[]) httpServletRequest
        .getAttribute("jakarta.servlet.request.X509Certificate");
    LOGGER.info("Endpoint called by client={}", certificates[0].getSubjectX500Principal());
```

## Sending a Client Certificate from the Client

The client needs no code changes compared to the HTTPS example. The `ClientConfig` creates `HttpClientSettings` from the `client` SSL bundle, which now also contains a key store. The HTTP client sends the certificate from this key store when the server asks for it:

```java
    // trust the certificates in the trust store of the SSL bundle
    HttpClientSettings settings = HttpClientSettings.ofSslBundle(sslBundles.getBundle(sslBundle));
```

Like in the HTTPS example, this works for every HTTP client library that Spring Boot supports, so there is no need for a separate Apache HttpClient version of this example anymore.

## Testing Mutual Authentication

The `SpringWsApplicationTest` starts the complete application on a free port, like in the [Hello World example](../spring-ws-hello-world/README.md#testing-the-web-service), and contains two test cases:

* `testListFlights()` calls the endpoint with our client, which receives flight 101.
* `testListFlightsWithoutClientCertificate()` calls the endpoint with a client that trusts the server, but has no certificate of its own. The server refuses the TLS handshake.

For the second test, we define an extra SSL bundle with only the trust store of the client, using the `properties` of `@SpringBootTest`:

```java
// an extra SSL bundle with only the trust store of the client: no client certificate
@SpringBootTest(webEnvironment = WebEnvironment.DEFINED_PORT,
    properties = {
        "spring.ssl.bundle.jks.no-client-certificate.truststore.location=classpath:ssl/client-truststore.p12",
        "spring.ssl.bundle.jks.no-client-certificate.truststore.password=client-truststore-p455w0rd",
        "spring.ssl.bundle.jks.no-client-certificate.truststore.type=PKCS12"})
class SpringWsApplicationTest {
```

The test builds a `WebServiceTemplate` that uses this bundle, and checks that the call fails with an `SSLHandshakeException`:

```java
  @Test
  void testListFlightsWithoutClientCertificate() {
    // a client that trusts the server, but has no certificate of its own
    HttpClientSettings settings =
        HttpClientSettings.ofSslBundle(sslBundles.getBundle("no-client-certificate"));
    WebServiceTemplate webServiceTemplate = webServiceTemplateBuilder
        .setMarshaller(jaxb2Marshaller).setUnmarshaller(jaxb2Marshaller)
        .httpMessageSenderFactory(WebServiceMessageSenderFactory.http(settings)).build();
    ObjectFactory factory = new ObjectFactory();

    assertThatThrownBy(() -> webServiceTemplate.marshalSendAndReceive(
        "https://localhost:" + PORT + "/codenotfound/ws/ticketagent",
        factory.createListFlightsRequest(factory.createTListFlights())))
        .isInstanceOf(WebServiceIOException.class).cause()
        // the server refuses the TLS handshake
        .isInstanceOf(SSLHandshakeException.class);
  }
```

On Java 25, the message of the exception is `Received fatal alert: certificate_required`: the server told the client that it has to send a certificate.

Open a command prompt in the project root folder and execute the following command (on Windows, use `mvnw` instead of `./mvnw`):

```bash
./mvnw test
```

The result is a successful build, in which the endpoint logs the subject of the client certificate:

```text
2026-12-15T06:57:11.790+01:00  INFO 16532 --- [io-63507-exec-4] c.c.ws.endpoint.TicketAgentEndpoint      : Endpoint called by client=CN=client
2026-12-15T06:57:11.813+01:00  INFO 16532 --- [           main] c.c.ws.client.TicketAgentClient          : Client received flights=[101]
[INFO] Tests run: 2, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 3.081 s -- in com.codenotfound.SpringWsApplicationTest
[INFO]
[INFO] Results:
[INFO]
[INFO] Tests run: 2, Failures: 0, Errors: 0, Skipped: 0
[INFO]
[INFO] BUILD SUCCESS
```

In this tutorial you learned how to set up mutual authentication between a Spring WS client and endpoint with Spring Boot SSL bundles, and how the endpoint can find out which client called it.

Next: learn how to sign SOAP messages with WS-Security, in the [Spring WS Digital Signature Example](../spring-ws-digital-signature/README.md).

If you found this sample useful or have a question you would like to ask, [open an issue or start a discussion on GitHub](https://github.com/code-not-found/spring-ws/issues).
