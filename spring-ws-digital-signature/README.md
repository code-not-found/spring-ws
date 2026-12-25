# Spring WS Digital Signature Example

_This tutorial is also on [codenotfound.com](https://codenotfound.com/blog/spring-ws-digital-signature/)._

In this tutorial, you're going to learn how to sign the SOAP messages between a [Spring Web Services](https://spring.io/projects/spring-ws) client and endpoint, and how to check these signatures, with WS-Security. We use [Spring Boot](https://spring.io/projects/spring-boot), [Apache WSS4J](https://ws.apache.org/wss4j/) and [Maven](https://maven.apache.org/).

Let's get started.

> [!TIP]
> If you want to learn more about Spring WS, head over to the [Spring WS tutorials page](../README.md).

## What is a Digital Signature?

A digital signature proves who sent a message, and that nobody changed it on the way. The sender calculates a hash of the message and encrypts it with its private key. The receiver decrypts the hash with the public key from the certificate of the sender, calculates the hash itself, and compares the two.

HTTPS also protects messages, but only on the connection between two points, and only while the messages travel. [WS-Security](https://docs.oasis-open.org/wss-m/wss/v1.1.1/os/wss-SOAPMessageSecurity-v1.1.1-os.html) protects the SOAP message itself: the signature is part of the message, in the SOAP header. It stays valid when the message passes through proxies or queues, and the receiver can store it as a proof.

In this example, the client signs every request and the endpoint checks the signature. The endpoint then signs its response, which the client checks:

```mermaid
flowchart TD
    A[TicketAgentClient] -->|request signed with client-keystore.p12| B[Wss4jSecurityInterceptor of the endpoint]
    B -->|signature checked with server-truststore.p12| C[TicketAgentEndpoint]
    C -->|response signed with server-keystore.p12| D[Wss4jSecurityInterceptor of the client]
    D -->|signature checked with client-truststore.p12| A
```

## General Project Overview

Tools used:

* Spring WS 5.1 (managed by Spring Boot)
* Apache WSS4J 4.0 (comes with Spring WS)
* Spring Boot 4.2
* Java 25
* Maven 3.10 (provided by the Maven wrapper)

The setup of the project is based on the [Spring WS Hello World Example](../spring-ws-hello-world/README.md), so check that tutorial for an explanation of the `pom.xml`, the code generation and the Spring Boot configuration. Instead of the Hello World WSDL, we use the `ticketagent.wsdl` from the [W3C WSDL 1.1 specification](https://www.w3.org/TR/wsdl11elementidentifiers/#Iri-ref-ex), like in the [Spring WS SOAPAction Header Example](../spring-ws-soapaction-header/README.md).

The WS-Security support of Spring WS is in a separate module, which brings in WSS4J and [Apache Santuario](https://santuario.apache.org/) (the XML signature library) as well. Spring Boot manages its version:

```xml
    <dependency>
      <groupId>org.springframework.ws</groupId>
      <artifactId>spring-ws-security</artifactId>
    </dependency>
```

The project has the following directory structure:

```text
spring-ws-digital-signature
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
    │   │       └── security
    │   │           └── SignatureInterceptorFactory.java
    │   └── resources
    │       ├── application.yml
    │       ├── ssl
    │       │   ├── client-keystore.p12
    │       │   ├── client-truststore.p12
    │       │   ├── server-keystore.p12
    │       │   └── server-truststore.p12
    │       └── wsdl
    │           └── ticketagent.wsdl
    └── test
        └── java/com/codenotfound
            └── SpringWsApplicationTest.java
```

## Creating the Keys and Certificates

Both sides need a key store with their own private key and certificate, to sign. And a trust store with the certificate of the other side, to check the signatures. These are the same four stores as in the [Spring WS Mutual Authentication Example](../spring-ws-mutual-authentication/README.md#creating-the-key-stores-and-trust-stores), and we create them with the same `keytool` commands. As the server certificate is not used for HTTPS here, it doesn't need a host name: we call it `CN=server`.

## Configuring the Keys with SSL Bundles

We don't use HTTPS in this example. But Spring Boot SSL bundles are a convenient place to configure key stores and trust stores, so we use them anyway. Spring Boot loads the stores, and we get them from the `SslBundles` bean. The `key.alias` tells which key in the key store signs the messages:

```yaml
  ssl:
    # the SSL bundles only hold the keys and certificates: the messages are signed, not sent over TLS
    bundle:
      jks:
        server:
          # the private key and certificate the server signs its responses with
          key:
            alias: server
          keystore:
            location: classpath:ssl/server-keystore.p12
            password: server-keystore-p455w0rd
            type: PKCS12
          # the certificate the server checks the signature of the requests with
          truststore:
            location: classpath:ssl/server-truststore.p12
            password: server-truststore-p455w0rd
            type: PKCS12
        client:
          # the private key and certificate the client signs its requests with
          key:
            alias: client
          keystore:
            location: classpath:ssl/client-keystore.p12
            password: client-keystore-p455w0rd
            type: PKCS12
          # the certificate the client checks the signature of the responses with
          truststore:
            location: classpath:ssl/client-truststore.p12
            password: client-truststore-p455w0rd
            type: PKCS12
```

> [!CAUTION]
> Don't put real passwords in the `application.yml`. Pass them in as environment variables, or load them from a secret store.

## Creating the Security Interceptor

The `Wss4jSecurityInterceptor` of Spring WS adds WS-Security to the messages, using WSS4J. It works on both sides: it is a client interceptor and an endpoint interceptor. Its settings come in two groups:

* The **securement** settings apply to outgoing messages. The actions `Timestamp Signature` add a time stamp and a signature. The signature is made with the private key that the username (the alias) points to, which is protected by the password.
* The **validation** settings apply to incoming messages. With the same actions, the interceptor rejects every message without a valid time stamp and signature.

WSS4J reads the keys from a `Crypto`. Its `Merlin` implementation accepts the key store and trust store that Spring Boot loaded for us.

As the client and the server use the same settings, a small factory creates the interceptor for both:

```java
public final class SignatureInterceptorFactory {

  // the parts of the message to sign: the body and the time stamp
  private static final String SIGNATURE_PARTS =
      "{}{" + WSS4JConstants.URI_SOAP11_ENV + "}Body;{}{" + WSS4JConstants.WSU_NS + "}Timestamp";

  private SignatureInterceptorFactory() {}

  public static Wss4jSecurityInterceptor create(SslBundle sslBundle) {
    // our own private key and certificate, and the certificate of the other side
    Merlin crypto = new Merlin();
    crypto.setKeyStore(sslBundle.getStores().getKeyStore());
    crypto.setTrustStore(sslBundle.getStores().getTrustStore());

    Wss4jSecurityInterceptor interceptor = new Wss4jSecurityInterceptor();
    // add a time stamp to the outgoing message and sign it with our private key
    interceptor.setSecurementActions("Timestamp Signature");
    interceptor.setSecurementUsername(sslBundle.getKey().getAlias());
    interceptor.setSecurementPassword(sslBundle.getStores().getKeyStorePassword());
    interceptor.setSecurementSignatureCrypto(crypto);
    interceptor.setSecurementSignatureParts(SIGNATURE_PARTS);
    // RSA with SHA-256 instead of the SHA-1 defaults of WSS4J
    interceptor.setSecurementSignatureAlgorithm(WSS4JConstants.RSA_SHA256);
    interceptor.setSecurementSignatureDigestAlgorithm(WSS4JConstants.SHA256);
    // check the time stamp and the signature of the incoming message
    interceptor.setValidationActions("Timestamp Signature");
    interceptor.setValidationSignatureCrypto(crypto);
    return interceptor;
  }
}
```

Two settings change the defaults of WSS4J:

* By default, WSS4J only signs the SOAP body. The time stamp would then not be protected, and anyone could replace it. So we sign both, by listing them in the signature parts: `{}{namespace}element`, separated by a `;`.
* By default, WSS4J signs with RSA and SHA-1. SHA-1 is no longer considered secure, so we choose SHA-256 for both the signature and the digest.

> [!NOTE]
> The time stamp protects against replay attacks: the receiver rejects a message whose time stamp has expired. WSS4J gives a time stamp a lifetime of 5 minutes by default.

## Signing on the Client

In the `ClientConfig`, we create the interceptor from the `client` bundle, and register it on the `WebServiceTemplate`:

```java
  @Bean
  WebServiceTemplate webServiceTemplate(WebServiceTemplateBuilder builder,
      Jaxb2Marshaller jaxb2Marshaller, SslBundles sslBundles,
      @Value("${app.ticketagent.uri}") String uri) {
    return builder.setMarshaller(jaxb2Marshaller).setUnmarshaller(jaxb2Marshaller)
        .setDefaultUri(uri)
        // sign the requests and check the signature of the responses
        .additionalInterceptors(SignatureInterceptorFactory.create(sslBundles.getBundle("client")))
        .build();
  }
```

## Signing on the Server

On the server, we create the interceptor from the `server` bundle, and register it for all endpoints with a `WsConfigurer`, like in the [Spring WS Log HTTP Headers Example](../spring-ws-log-http-headers/README.md):

```java
@Configuration
public class WebServiceConfig implements WsConfigurer {

  private final SslBundles sslBundles;

  public WebServiceConfig(SslBundles sslBundles) {
    this.sslBundles = sslBundles;
  }

  @Override
  public void addInterceptors(List<EndpointInterceptor> interceptors) {
    // check the signature of the requests and sign the responses
    interceptors.add(SignatureInterceptorFactory.create(sslBundles.getBundle("server")));
  }
}
```

The client code and the endpoint don't change: the interceptors do all the work.

## What a Signed Message Looks Like

This is the request that the client sends, with the long values shortened. The `Security` header contains the `Timestamp` and the `Signature`. The `SignedInfo` lists a `Reference` to each signed part, with its digest. The `KeyInfo` tells the server which certificate to check the signature with: the one of `CN=client`.

<!-- readme-check: skip -->
```xml
<SOAP-ENV:Envelope xmlns:SOAP-ENV="http://schemas.xmlsoap.org/soap/envelope/">
  <SOAP-ENV:Header>
    <wsse:Security xmlns:wsse="http://docs.oasis-open.org/wss/2004/01/oasis-200401-wss-wssecurity-secext-1.0.xsd" xmlns:wsu="http://docs.oasis-open.org/wss/2004/01/oasis-200401-wss-wssecurity-utility-1.0.xsd" SOAP-ENV:mustUnderstand="1">
      <ds:Signature xmlns:ds="http://www.w3.org/2000/09/xmldsig#" Id="SIG-c901f5e6-...">
        <ds:SignedInfo>
          <ds:CanonicalizationMethod Algorithm="http://www.w3.org/2001/10/xml-exc-c14n#">...</ds:CanonicalizationMethod>
          <ds:SignatureMethod Algorithm="http://www.w3.org/2001/04/xmldsig-more#rsa-sha256"/>
          <ds:Reference URI="#id-ad326c6a-...">
            <ds:Transforms>...</ds:Transforms>
            <ds:DigestMethod Algorithm="http://www.w3.org/2001/04/xmlenc#sha256"/>
            <ds:DigestValue>yQomNM4uWi55SV1yaDmY/+Pjjc0s+5UUkgl+waMZqXo=</ds:DigestValue>
          </ds:Reference>
          <ds:Reference URI="#TS-1f9298ce-...">
            <ds:Transforms>...</ds:Transforms>
            <ds:DigestMethod Algorithm="http://www.w3.org/2001/04/xmlenc#sha256"/>
            <ds:DigestValue>O2csgjE4dGhPkhzLGMSyPTJyRbLSFXo3LqpMUobLyio=</ds:DigestValue>
          </ds:Reference>
        </ds:SignedInfo>
        <ds:SignatureValue>p4daG1vfort7Jyq05TpRuYpY3BKZzpB0enDlEGfXs+Hk...</ds:SignatureValue>
        <ds:KeyInfo Id="KI-ae57aec9-...">
          <wsse:SecurityTokenReference wsu:Id="STR-6aa341a9-...">
            <ds:X509Data>
              <ds:X509IssuerSerial>
                <ds:X509IssuerName>CN=client</ds:X509IssuerName>
                <ds:X509SerialNumber>7579518748108734947</ds:X509SerialNumber>
              </ds:X509IssuerSerial>
            </ds:X509Data>
          </wsse:SecurityTokenReference>
        </ds:KeyInfo>
      </ds:Signature>
      <wsu:Timestamp wsu:Id="TS-1f9298ce-...">
        <wsu:Created>2026-12-15T06:02:52.661Z</wsu:Created>
        <wsu:Expires>2026-12-15T06:07:52.661Z</wsu:Expires>
      </wsu:Timestamp>
    </wsse:Security>
  </SOAP-ENV:Header>
  <SOAP-ENV:Body xmlns:wsu="http://docs.oasis-open.org/wss/2004/01/oasis-200401-wss-wssecurity-utility-1.0.xsd" wsu:Id="id-ad326c6a-...">
    <ns3:listFlightsRequest xmlns:ns3="http://example.org/TicketAgent.xsd"/>
  </SOAP-ENV:Body>
</SOAP-ENV:Envelope>
```

The response of the server looks the same, signed with the key of `CN=server`. It also contains a `SignatureConfirmation` with the signature value of the request: proof that the server received the request that the client signed.

> [!TIP]
> To log the messages that the client sends and receives, set the log level of `org.springframework.ws.client.MessageTracing` to `TRACE`.

## Testing the Digital Signature

The `SpringWsApplicationTest` starts the complete application on a free port, like in the [Hello World example](../spring-ws-hello-world/README.md#testing-the-web-service). It contains three test cases:

* `testListFlights()` calls the endpoint with our client, which receives flight 101: the server accepted the signature of the request, and the client accepted the signature of the response.
* `testListFlightsWithoutSignature()` calls the endpoint with a `WebServiceTemplate` without the security interceptor.
* `testListFlightsWithChangedMessage()` signs the request, and then changes its body, like an attacker between the client and the server would.

In both negative cases, the server answers with a SOAP fault. The fault only says `Security processing failed`: telling an attacker what is wrong would help them. The server logs the real reason, which the `OutputCaptureExtension` of Spring Boot lets us check:

```java
  @Test
  void testListFlightsWithChangedMessage(CapturedOutput output) {
    // changes the request after it is signed, like an attacker between client and server
    ClientInterceptor changeRequest = new ClientInterceptorAdapter() {
      @Override
      public boolean handleRequest(MessageContext messageContext) {
        try {
          ((SaajSoapMessage) messageContext.getRequest()).getSaajMessage().getSOAPBody()
              .getFirstChild().setTextContent("changed");
        } catch (SOAPException e) {
          throw new IllegalStateException(e);
        }
        return true;
      }
    };
    WebServiceTemplate webServiceTemplate = webServiceTemplateBuilder
        .setMarshaller(jaxb2Marshaller).setUnmarshaller(jaxb2Marshaller)
        .interceptors(SignatureInterceptorFactory.create(sslBundles.getBundle("client")),
            changeRequest)
        .build();
    ObjectFactory factory = new ObjectFactory();

    assertThatThrownBy(() -> webServiceTemplate.marshalSendAndReceive(
        "http://localhost:" + PORT + "/codenotfound/ws/ticketagent",
        factory.createListFlightsRequest(factory.createTListFlights())))
        .isInstanceOf(SoapFaultClientException.class).hasMessage("Security processing failed");
    assertThat(output)
        .contains("Could not validate request: The signature or decryption was invalid");
  }
```

The interceptors of a `WebServiceTemplate` handle a request in the order in which they are registered. So the security interceptor signs the request first, and the `changeRequest` interceptor changes it afterwards.

Open a command prompt in the project root folder and execute the following command (on Windows, use `mvnw` instead of `./mvnw`):

```bash
./mvnw test
```

The result is a successful build, in which the server logs why it rejected the two invalid requests:

```text
2026-12-15T07:04:00.042+01:00  WARN 16264 --- [io-59188-exec-1] o.s.w.s.s.w.Wss4jSecurityInterceptor     : Could not validate request: No WS-Security header found
2026-12-15T07:04:00.283+01:00  INFO 16264 --- [           main] c.c.ws.client.TicketAgentClient          : Client received flights=[101]
2026-12-15T07:04:00.321+01:00  WARN 16264 --- [io-59188-exec-3] o.s.w.s.s.w.Wss4jSecurityInterceptor     : Could not validate request: The signature or decryption was invalid
[INFO] Tests run: 3, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 3.259 s -- in com.codenotfound.SpringWsApplicationTest
[INFO]
[INFO] Results:
[INFO]
[INFO] Tests run: 3, Failures: 0, Errors: 0, Skipped: 0
[INFO]
[INFO] BUILD SUCCESS
```

In this tutorial you learned how to sign SOAP messages with WS-Security and check the signatures, on both the client and the server, using the `Wss4jSecurityInterceptor` of Spring WS.

Next: learn how to encrypt the content of SOAP messages, in the [Spring WS Encryption Example](../spring-ws-encryption/README.md).

If you found this sample useful or have a question you would like to ask, [open an issue or start a discussion on GitHub](https://github.com/code-not-found/spring-ws/issues).
