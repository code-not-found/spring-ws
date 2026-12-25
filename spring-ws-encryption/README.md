# Spring WS Encryption Example

_This tutorial is also on [codenotfound.com](https://codenotfound.com/blog/spring-ws-encryption/)._

In this tutorial, you're going to learn how to encrypt the content of the SOAP messages between a [Spring Web Services](https://spring.io/projects/spring-ws) client and endpoint, and how to decrypt it, with WS-Security. We use [Spring Boot](https://spring.io/projects/spring-boot), [Apache WSS4J](https://ws.apache.org/wss4j/) and [Maven](https://maven.apache.org/).

Let's get started.

> [!TIP]
> If you want to learn more about Spring WS, head over to the [Spring WS tutorials page](../README.md).

## What is WS-Security Encryption?

Encryption makes a message unreadable for everyone except the receiver. [WS-Security](https://docs.oasis-open.org/wss-m/wss/v1.1.1/os/wss-SOAPMessageSecurity-v1.1.1-os.html) encrypts in two steps, because encrypting large data with RSA is slow:

1. The sender generates a random symmetric key, and encrypts the content of the message with it.
2. The sender encrypts this symmetric key with the public key from the certificate of the receiver, and adds it to the SOAP header.

Only the receiver has the matching private key, so only the receiver can decrypt the symmetric key, and with it the message.

Like a [digital signature](../spring-ws-digital-signature/README.md), the encryption is part of the SOAP message itself. Unlike HTTPS, it protects the message end to end: also in proxies, queues and log files between the client and the server.

In this example, the client encrypts every request for the server, and the server encrypts its response for the client:

```mermaid
flowchart TD
    A[TicketAgentClient] -->|request encrypted with client-truststore.p12| B[Wss4jSecurityInterceptor of the endpoint]
    B -->|request decrypted with server-keystore.p12| C[TicketAgentEndpoint]
    C -->|response encrypted with server-truststore.p12| D[Wss4jSecurityInterceptor of the client]
    D -->|response decrypted with client-keystore.p12| A
```

## General Project Overview

Tools used:

* Spring WS 5.1 (managed by Spring Boot)
* Apache WSS4J 4.0 (comes with Spring WS)
* Spring Boot 4.2
* Java 25
* Maven 3.10 (provided by the Maven wrapper)

The project is a copy of the [Spring WS Digital Signature Example](../spring-ws-digital-signature/README.md), so check that tutorial for the `spring-ws-security` dependency and the use of SSL bundles. And the [Spring WS Hello World Example](../spring-ws-hello-world/README.md) for an explanation of the `pom.xml`, the code generation and the Spring Boot configuration.

The project has the following directory structure:

```text
spring-ws-encryption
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
    │   │           └── EncryptionInterceptorFactory.java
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

## The Keys and Certificates

We need the same four stores as for the digital signature, created with the same `keytool` commands as in the [Spring WS Mutual Authentication Example](../spring-ws-mutual-authentication/README.md#creating-the-key-stores-and-trust-stores). But each side uses them the other way around:

* The trust store holds the certificate of the other side. Its public key **encrypts** the outgoing messages.
* The key store holds our own private key. It **decrypts** the incoming messages.

Again, we let Spring Boot load the stores with SSL bundles:

```yaml
  ssl:
    # the SSL bundles only hold the keys and certificates: the messages are encrypted, not sent over TLS
    bundle:
      jks:
        server:
          # the private key the server decrypts the requests with
          keystore:
            location: classpath:ssl/server-keystore.p12
            password: server-keystore-p455w0rd
            type: PKCS12
          # the certificate of the client, to encrypt the responses with
          truststore:
            location: classpath:ssl/server-truststore.p12
            password: server-truststore-p455w0rd
            type: PKCS12
        client:
          # the private key the client decrypts the responses with
          keystore:
            location: classpath:ssl/client-keystore.p12
            password: client-keystore-p455w0rd
            type: PKCS12
          # the certificate of the server, to encrypt the requests with
          truststore:
            location: classpath:ssl/client-truststore.p12
            password: client-truststore-p455w0rd
            type: PKCS12
```

> [!CAUTION]
> Don't put real passwords in the `application.yml`. Pass them in as environment variables, or load them from a secret store.

## Creating the Security Interceptor

The `Wss4jSecurityInterceptor` of Spring WS encrypts the outgoing messages (the **securement** settings) and decrypts the incoming ones (the **validation** settings), both with the action `Encrypt`. A small factory creates it for the client and the server:

```java
  public static Wss4jSecurityInterceptor create(SslBundle sslBundle, String encryptionUser,
      String encryptionParts) {
    Merlin crypto = new Merlin();
    crypto.setKeyStore(sslBundle.getStores().getKeyStore());
    crypto.setTrustStore(sslBundle.getStores().getTrustStore());

    Wss4jSecurityInterceptor interceptor = new Wss4jSecurityInterceptor();
    // encrypt the outgoing message with the public key of the other side
    interceptor.setSecurementActions("Encrypt");
    interceptor.setSecurementEncryptionUser(encryptionUser);
    interceptor.setSecurementEncryptionCrypto(crypto);
    interceptor.setSecurementEncryptionParts(encryptionParts);
    // AES-256 in GCM mode instead of the AES-128 in CBC mode default of WSS4J
    interceptor.setSecurementEncryptionSymAlgorithm(WSS4JConstants.AES_256_GCM);
    // decrypt the incoming message with our own private key
    interceptor.setValidationActions("Encrypt");
    interceptor.setValidationDecryptionCrypto(crypto);
    // gives WSS4J the password of our private key
    KeyStoreCallbackHandler callbackHandler = new KeyStoreCallbackHandler();
    callbackHandler.setPrivateKeyPassword(sslBundle.getStores().getKeyStorePassword());
    interceptor.setValidationCallbackHandler(callbackHandler);
    return interceptor;
  }
```

A few things to note:

* The encryption user is the alias of the certificate of the other side in the trust store: `server` on the client, and `client` on the server.
* WSS4J encrypts with AES-128 in CBC mode by default. CBC mode doesn't detect changes to the encrypted data, and has known attacks on XML encryption. So we choose AES-256 in GCM mode, which does detect them. The symmetric key itself is encrypted with RSA-OAEP, the default.
* To decrypt, WSS4J asks a callback handler for the password of the private key. The `KeyStoreCallbackHandler` of Spring WS returns the password that we give it.

> [!NOTE]
> Encryption doesn't prove who sent a message: anyone with the public certificate of the server can encrypt a request for it. To prove that as well, combine it with a signature, for example with the actions `Timestamp Signature Encrypt`.

### What to Encrypt

The encryption parts tell WSS4J which elements to encrypt, in the format `{mode}{namespace}element`. By default, WSS4J encrypts the complete content of the SOAP body, including the payload root element. That breaks Spring WS: it chooses the endpoint method by the payload root element (the `@PayloadRoot` annotation), *before* the interceptors run and decrypt the message. The server then only sees an `EncryptedData` element, and answers with a 404:

```text
No endpoint mapping found for [SaajSoapMessage {http://www.w3.org/2001/04/xmlenc#}EncryptedData]
```

So we encrypt the content of the payload root element, with the `Content` mode, and keep the element itself readable. On the client, the `listFlightsRequest` element:

```java
        // encrypt the content of the requests for the server, and decrypt the responses
        .additionalInterceptors(EncryptionInterceptorFactory.create(sslBundles.getBundle("client"),
            "server", "{Content}{http://example.org/TicketAgent.xsd}listFlightsRequest"))
```

And on the server, the `listFlightsResponse` element, using a `WsConfigurer` like in the [Spring WS Log HTTP Headers Example](../spring-ws-log-http-headers/README.md):

```java
  @Override
  public void addInterceptors(List<EndpointInterceptor> interceptors) {
    // decrypt the requests, and encrypt the content of the responses for the client
    interceptors.add(EncryptionInterceptorFactory.create(sslBundles.getBundle("server"), "client",
        "{Content}{http://example.org/TicketAgent.xsd}listFlightsResponse"));
  }
```

> [!TIP]
> With the `Element` mode instead of `Content`, WSS4J encrypts the element itself too. You can list several parts, separated by a `;`.

The client and the endpoint don't know about the encryption: the endpoint receives the decrypted request.

## What an Encrypted Message Looks Like

This is the request that the client sends, with the long values shortened. The `EncryptedKey` in the `Security` header contains the symmetric key, encrypted with RSA-OAEP for the certificate of `CN=server`. The `EncryptedData` in the body contains the start city, end city and travel date, encrypted with AES-256-GCM:

<!-- readme-check: skip -->
```xml
<SOAP-ENV:Envelope xmlns:SOAP-ENV="http://schemas.xmlsoap.org/soap/envelope/">
  <SOAP-ENV:Header>
    <wsse:Security xmlns:wsse="http://docs.oasis-open.org/wss/2004/01/oasis-200401-wss-wssecurity-secext-1.0.xsd" xmlns:wsu="http://docs.oasis-open.org/wss/2004/01/oasis-200401-wss-wssecurity-utility-1.0.xsd" SOAP-ENV:mustUnderstand="1">
      <xenc:EncryptedKey xmlns:xenc="http://www.w3.org/2001/04/xmlenc#" Id="EK-f16bcfbc-...">
        <xenc:EncryptionMethod Algorithm="http://www.w3.org/2001/04/xmlenc#rsa-oaep-mgf1p"/>
        <ds:KeyInfo xmlns:ds="http://www.w3.org/2000/09/xmldsig#">
          <wsse:SecurityTokenReference>
            <ds:X509Data>
              <ds:X509IssuerSerial>
                <ds:X509IssuerName>CN=server</ds:X509IssuerName>
                <ds:X509SerialNumber>1482868649400346028</ds:X509SerialNumber>
              </ds:X509IssuerSerial>
            </ds:X509Data>
          </wsse:SecurityTokenReference>
        </ds:KeyInfo>
        <xenc:CipherData>
          <xenc:CipherValue>dkgm3Yogen8nNK5U99FA7PWt/NQRYucHcCG469Qheu92...</xenc:CipherValue>
        </xenc:CipherData>
        <xenc:ReferenceList>
          <xenc:DataReference URI="#ED-6cecc029-..."/>
        </xenc:ReferenceList>
      </xenc:EncryptedKey>
    </wsse:Security>
  </SOAP-ENV:Header>
  <SOAP-ENV:Body>
    <ns3:listFlightsRequest xmlns:ns3="http://example.org/TicketAgent.xsd">
      <xenc:EncryptedData xmlns:xenc="http://www.w3.org/2001/04/xmlenc#" Id="ED-6cecc029-..." Type="http://www.w3.org/2001/04/xmlenc#Content">
        <xenc:EncryptionMethod Algorithm="http://www.w3.org/2009/xmlenc11#aes256-gcm"/>
        <ds:KeyInfo xmlns:ds="http://www.w3.org/2000/09/xmldsig#">
          <wsse:SecurityTokenReference xmlns:wsse="http://docs.oasis-open.org/wss/2004/01/oasis-200401-wss-wssecurity-secext-1.0.xsd" xmlns:wsse11="http://docs.oasis-open.org/wss/oasis-wss-wssecurity-secext-1.1.xsd" wsse11:TokenType="http://docs.oasis-open.org/wss/oasis-wss-soap-message-security-1.1#EncryptedKey">
            <wsse:Reference URI="#EK-f16bcfbc-..."/>
          </wsse:SecurityTokenReference>
        </ds:KeyInfo>
        <xenc:CipherData>
          <xenc:CipherValue>vG74iLSdTL3WpHmi81k9vNCGI7+qQ/4TycC3Kwz07jYL...</xenc:CipherValue>
        </xenc:CipherData>
      </xenc:EncryptedData>
    </ns3:listFlightsRequest>
  </SOAP-ENV:Body>
</SOAP-ENV:Envelope>
```

The response of the server looks the same, with the content of the `listFlightsResponse` encrypted for the certificate of `CN=client`.

> [!TIP]
> To log the messages that the client sends and receives, set the log level of `org.springframework.ws.client.MessageTracing` to `TRACE`. It logs the messages as they go over the network: the request after it is encrypted, and the response before it is decrypted.

## Testing the Encryption

The `SpringWsApplicationTest` starts the complete application on a free port, like in the [Hello World example](../spring-ws-hello-world/README.md#testing-the-web-service). It contains three test cases:

* `testListFlights()` calls the endpoint with our client, which receives flight 101: the server decrypted the request, and the client decrypted the response.
* `testRequestIsEncrypted()` checks that the request is really encrypted when it leaves the client.
* `testListFlightsWithoutEncryption()` calls the endpoint with a `WebServiceTemplate` without the security interceptor. The server rejects the request with the SOAP fault `Security processing failed`, and logs the real reason.

To see what goes over the network, `testRequestIsEncrypted()` registers a second interceptor after the security interceptor. It records the request after the encryption:

```java
  @Test
  void testRequestIsEncrypted() {
    // records the request after it is encrypted, as it goes over the network
    ByteArrayOutputStream sentRequest = new ByteArrayOutputStream();
    ClientInterceptor recordRequest = new ClientInterceptorAdapter() {
      @Override
      public boolean handleRequest(MessageContext messageContext) {
        try {
          messageContext.getRequest().writeTo(sentRequest);
        } catch (IOException e) {
          throw new UncheckedIOException(e);
        }
        return true;
      }
    };
    WebServiceTemplate webServiceTemplate = webServiceTemplateBuilder
        .setMarshaller(jaxb2Marshaller).setUnmarshaller(jaxb2Marshaller)
        .interceptors(EncryptionInterceptorFactory.create(sslBundles.getBundle("client"), "server",
            "{Content}{http://example.org/TicketAgent.xsd}listFlightsRequest"), recordRequest)
        .build();

    JAXBElement<?> response =
        (JAXBElement<?>) webServiceTemplate.marshalSendAndReceive(URI, listFlightsRequest());

    assertThat(response.getName().getLocalPart()).isEqualTo("listFlightsResponse");
    // the root element is still readable, its content is not
    assertThat(sentRequest.toString(StandardCharsets.UTF_8)).contains("listFlightsRequest")
        .contains("EncryptedData").doesNotContain("Brussels");
  }
```

Open a command prompt in the project root folder and execute the following command (on Windows, use `mvnw` instead of `./mvnw`):

```bash
./mvnw test
```

The result is a successful build. The server rejects the unencrypted request, and receives the decrypted content of the two encrypted ones:

```text
2026-12-15T07:12:14.444+01:00  WARN 5728 --- [io-50451-exec-1] o.s.w.s.s.w.Wss4jSecurityInterceptor     : Could not validate request: No WS-Security header found
2026-12-15T07:12:14.634+01:00  INFO 5728 --- [io-50451-exec-2] c.c.ws.endpoint.TicketAgentEndpoint      : Endpoint received request for flights from Brussels to Paris on 2027-01-15
2026-12-15T07:12:14.675+01:00  INFO 5728 --- [           main] c.c.ws.client.TicketAgentClient          : Client received flights=[101]
2026-12-15T07:12:14.707+01:00  INFO 5728 --- [io-50451-exec-5] c.c.ws.endpoint.TicketAgentEndpoint      : Endpoint received request for flights from Brussels to Paris on 2027-01-15
[INFO] Tests run: 3, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 3.179 s -- in com.codenotfound.SpringWsApplicationTest
[INFO]
[INFO] Results:
[INFO]
[INFO] Tests run: 3, Failures: 0, Errors: 0, Skipped: 0
[INFO]
[INFO] BUILD SUCCESS
```

In this tutorial you learned how to encrypt and decrypt the content of SOAP messages with WS-Security, on both the client and the server, using the `Wss4jSecurityInterceptor` of Spring WS.

This is the last tutorial: head back to the [Spring WS tutorials page](../README.md) for the complete list.

If you found this sample useful or have a question you would like to ask, [open an issue or start a discussion on GitHub](https://github.com/code-not-found/spring-ws/issues).
