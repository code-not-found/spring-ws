# Spring WS HTTPS Example

_This tutorial is also on [codenotfound.com](https://codenotfound.com/blog/spring-ws-https/)._

In this tutorial, you're going to learn how to expose a [Spring Web Services](https://spring.io/projects/spring-ws) endpoint over HTTPS, and how to call it from a Spring WS client. We use the SSL bundles of [Spring Boot](https://spring.io/projects/spring-boot), and [Maven](https://maven.apache.org/).

Let's get started.

> [!TIP]
> If you want to learn more about Spring WS, head over to the [Spring WS tutorials page](../README.md).

## What is HTTPS?

[HTTPS](https://en.wikipedia.org/wiki/HTTPS) is HTTP over a connection that is encrypted with [Transport Layer Security](https://en.wikipedia.org/wiki/Transport_Layer_Security) (TLS). It gives you two things:

* **Authentication of the server**: the server proves its identity with a certificate, and the client checks that it trusts this certificate.
* **Encryption**: nobody between the client and the server can read or change the messages.

The server needs a key store with its private key and certificate. The client needs a trust store with the certificates it trusts:

```mermaid
flowchart TD
    A[TicketAgentClient] -->|TLS handshake| B[Tomcat]
    B -->|certificate from server-keystore.p12| A
    A -->|checks it against client-truststore.p12| C{trusted?}
    C -->|yes| D[encrypted SOAP messages to TicketAgentEndpoint]
    C -->|no| E[SSLHandshakeException]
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
spring-ws-https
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
    │       │   ├── client-truststore.p12
    │       │   ├── server-keystore.p12
    │       │   └── server.crt
    │       └── wsdl
    │           └── ticketagent.wsdl
    └── test
        └── java/com/codenotfound
            └── SpringWsApplicationTest.java
```

## Creating the Key Store and Trust Store

We create the key store and trust store with `keytool`, which comes with the JDK. Both use the standard PKCS12 format.

First, we generate a key pair and a self-signed certificate for the server, in `server-keystore.p12`. The client checks that the host name in the address it calls matches the certificate. So the certificate contains `localhost` and `127.0.0.1` as subject alternative names (SAN).

<!-- readme-check: skip -->
```bash
keytool -genkeypair -alias server -keyalg RSA -keysize 2048 -validity 3650 \
  -dname "CN=localhost" -ext "SAN=dns:localhost,ip:127.0.0.1" \
  -keystore server-keystore.p12 -storetype PKCS12 -storepass server-keystore-p455w0rd
```

Then we export the certificate of the server to `server.crt`, and import it in the trust store of the client, `client-truststore.p12`:

<!-- readme-check: skip -->
```bash
keytool -exportcert -alias server -keystore server-keystore.p12 \
  -storepass server-keystore-p455w0rd -rfc -file server.crt
keytool -importcert -alias server -file server.crt -noprompt \
  -keystore client-truststore.p12 -storetype PKCS12 -storepass client-truststore-p455w0rd
```

> [!NOTE]
> A self-signed certificate is fine for a tutorial or a test. In production, the server uses a certificate that is signed by a certificate authority (CA), and the client trusts that CA. The certificate in this example is valid until December 2036. To renew it, run the commands above again.

## Configuring the SSL Bundles

A Spring Boot [SSL bundle](https://docs.spring.io/spring-boot/reference/features/ssl.html) groups the key store and trust store settings under a name. We define two bundles in the `application.yml`, one for each side:

```yaml
  ssl:
    bundle:
      jks:
        # the key store of the server, which holds its private key and certificate
        server:
          keystore:
            location: classpath:ssl/server-keystore.p12
            password: server-keystore-p455w0rd
            type: PKCS12
        # the trust store of the client, which holds the certificate of the server
        client:
          truststore:
            location: classpath:ssl/client-truststore.p12
            password: client-truststore-p455w0rd
            type: PKCS12
```

> [!CAUTION]
> Don't put real passwords in the `application.yml`. Pass them in as environment variables, or load them from a secret store.

## Setting Up HTTPS on the Server

The `server.ssl.bundle` property tells the embedded Tomcat to use the `server` bundle. Tomcat then only accepts HTTPS on the server port. We use port `8443`, the usual port for HTTPS in development:

```yaml
server:
  port: 8443
  ssl:
    # the SSL bundle with the private key and certificate of the server
    bundle: server
```

That's all for the server: the endpoint itself doesn't change.

## Setting Up HTTPS on the Client

The client calls the `https` address of the service, and uses the `client` bundle:

```yaml
app:
  ticketagent:
    # address of the Ticket Agent web service, used by the client
    uri: https://localhost:${server.port}/codenotfound/ws/ticketagent
    # the SSL bundle the client uses to check the certificate of the server
    ssl-bundle: client
```

In the `ClientConfig`, we get the bundle from the `SslBundles` bean of Spring Boot, and create `HttpClientSettings` with it. Like the timeouts in the [Spring WS Client Timeout Example](../spring-ws-client-timeout/README.md), we pass these settings to the `WebServiceTemplateBuilder`:

```java
  @Bean
  WebServiceTemplate webServiceTemplate(WebServiceTemplateBuilder builder,
      Jaxb2Marshaller jaxb2Marshaller, SslBundles sslBundles,
      @Value("${app.ticketagent.uri}") String uri,
      @Value("${app.ticketagent.ssl-bundle}") String sslBundle) {
    // trust the certificates in the trust store of the SSL bundle
    HttpClientSettings settings = HttpClientSettings.ofSslBundle(sslBundles.getBundle(sslBundle));

    return builder.setMarshaller(jaxb2Marshaller).setUnmarshaller(jaxb2Marshaller)
        .setDefaultUri(uri)
        // send the messages with an HTTP client that uses the SSL bundle
        .httpMessageSenderFactory(WebServiceMessageSenderFactory.http(settings)).build();
  }
```

This works for every HTTP client library that Spring Boot supports, so there is no need for a separate Apache HttpClient version of this example anymore. And as the certificate contains the right host name, there is also no need to turn off the host name verification, like the old version of this example did.

> [!TIP]
> If all HTTP clients of your application use the same SSL bundle, set the `spring.http.clients.ssl.bundle` property instead, and leave out the `HttpClientSettings`.

## Testing the Web Service over HTTPS

The `SpringWsApplicationTest` starts the complete application on a free port, like in the [Hello World example](../spring-ws-hello-world/README.md#testing-the-web-service), and contains two test cases:

* `testListFlights()` calls the endpoint with our client, which receives flight 101 over HTTPS.
* `testListFlightsWithoutTrustStore()` calls the endpoint with a `WebServiceTemplate` that only trusts the certificate authorities of the JDK. It doesn't trust our self-signed certificate, so the TLS handshake fails.

```java
  @Test
  void testListFlightsWithoutTrustStore() {
    // a WebServiceTemplate with the default trust store of the JDK
    WebServiceTemplate webServiceTemplate = new WebServiceTemplate(jaxb2Marshaller);
    ObjectFactory factory = new ObjectFactory();

    assertThatThrownBy(() -> webServiceTemplate.marshalSendAndReceive(
        "https://localhost:" + PORT + "/codenotfound/ws/ticketagent",
        factory.createListFlightsRequest(factory.createTListFlights())))
        .isInstanceOf(WebServiceIOException.class).cause()
        .isInstanceOf(SSLHandshakeException.class);
  }
```

The cause of the `SSLHandshakeException` is the well-known `PKIX path building failed`: the client can't build a chain from the certificate of the server to a certificate it trusts.

Open a command prompt in the project root folder and execute the following command (on Windows, use `mvnw` instead of `./mvnw`):

```bash
./mvnw test
```

The result is a successful build:

```text
2026-12-15T06:52:05.693+01:00  INFO 16840 --- [           main] c.c.ws.client.TicketAgentClient          : Client received flights=[101]
[INFO] Tests run: 2, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 3.163 s -- in com.codenotfound.SpringWsApplicationTest
[INFO]
[INFO] Results:
[INFO]
[INFO] Tests run: 2, Failures: 0, Errors: 0, Skipped: 0
[INFO]
[INFO] BUILD SUCCESS
```

## Trying It Out

Start the application with `./mvnw spring-boot:run`, and call the endpoint with `curl`. Like any client, `curl` has to trust the certificate of the server: pass it with `--cacert`.

```bash
curl --cacert src/main/resources/ssl/server.crt -H "Content-Type: text/xml" -d '<soapenv:Envelope xmlns:soapenv="http://schemas.xmlsoap.org/soap/envelope/" xmlns:tic="http://example.org/TicketAgent.xsd"><soapenv:Body><tic:listFlightsRequest/></soapenv:Body></soapenv:Envelope>' https://localhost:8443/codenotfound/ws/ticketagent
```

The endpoint answers with flight 101:

```text
<SOAP-ENV:Envelope xmlns:SOAP-ENV="http://schemas.xmlsoap.org/soap/envelope/"><SOAP-ENV:Header/><SOAP-ENV:Body><ns3:listFlightsResponse xmlns:ns3="http://example.org/TicketAgent.xsd"><flightNumber>101</flightNumber></ns3:listFlightsResponse></SOAP-ENV:Body></SOAP-ENV:Envelope>
```

Without `--cacert`, `curl` refuses to connect, because it doesn't trust the certificate. And a request to `http://localhost:8443` gets a `400 Bad Request`: the port only accepts HTTPS.

In this tutorial you learned how to expose a Spring WS endpoint over HTTPS and call it from a Spring WS client, using Spring Boot SSL bundles.

Next: learn how the client can prove its identity to the server with a certificate as well, in the [Spring WS Mutual Authentication Example](../spring-ws-mutual-authentication/README.md).

If you found this sample useful or have a question you would like to ask, [open an issue or start a discussion on GitHub](https://github.com/code-not-found/spring-ws/issues).
